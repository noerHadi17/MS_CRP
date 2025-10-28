package com.wms.crp.service;

import com.wms.crp.dto.CrpDtos.*;
import com.wms.crp.dto.request.QA;
import com.wms.crp.dto.request.SubmitAnswersRequest;
import com.wms.crp.entity.CustomerAnswer;
import com.wms.crp.kafka.AuditEventProducer;
import com.wms.crp.repository.CustomerAnswerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("AnswerService Unit Tests")
class AnswerServiceTest {

    @Mock
    private ScoringService scoringService;

    @Mock
    private CustomerAnswerRepository answerRepository;

    @Mock
    private AuditEventProducer auditEventProducer;

    @Mock
    private RestTemplate restTemplate;

    @InjectMocks
    private AnswerService answerService;

    @Captor
    private ArgumentCaptor<List<CustomerAnswer>> customerAnswerListCaptor;

    @Captor
    private ArgumentCaptor<HttpEntity<String>> httpEntityCaptor;

    private UUID customerId;
    private UUID questionId1;
    private UUID questionId2;
    private UUID answerId1;
    private UUID answerId2;
    private UUID riskProfileId;
    private SubmitAnswersRequest submitAnswersRequest;
    private ScoreResponse scoreResponse;
    private RiskProfile riskProfile;

    @BeforeEach
    void setUp() {
        // Initialize test data
        customerId = UUID.randomUUID();
        questionId1 = UUID.randomUUID();
        questionId2 = UUID.randomUUID();
        answerId1 = UUID.randomUUID();
        answerId2 = UUID.randomUUID();
        riskProfileId = UUID.randomUUID();

        // Create test request
        QA qa1 = new QA(questionId1, answerId1);
        QA qa2 = new QA(questionId2, answerId2);
        submitAnswersRequest = new SubmitAnswersRequest(Arrays.asList(qa1, qa2));

        // Create test response
        riskProfile = RiskProfile.builder()
                .riskProfileId(riskProfileId)
                .riskProfileName("Conservative")
                .build();

        scoreResponse = ScoreResponse.builder()
                .totalScore(75)
                .riskProfile(riskProfile)
                .insight("Low risk tolerance")
                .build();

        // Set the RestTemplate mock via reflection
        ReflectionTestUtils.setField(answerService, "restTemplate", restTemplate);
        ReflectionTestUtils.setField(answerService, "customerBaseUrl", "http://localhost:8080");
    }

    @Test
    @DisplayName("validate() should return ScoreResponse from ScoringService")
    void testValidate_Success() {
        // Arrange
        when(scoringService.calculate(anyList())).thenReturn(scoreResponse);

        // Act
        ScoreResponse result = answerService.validate(customerId, submitAnswersRequest);

        // Assert
        assertNotNull(result);
        assertEquals(75, result.getTotalScore());
        assertEquals(riskProfileId, result.getRiskProfile().getRiskProfileId());
        assertEquals("Conservative", result.getRiskProfile().getRiskProfileName());
        assertEquals("Low risk tolerance", result.getInsight());

        verify(scoringService, times(1)).calculate(submitAnswersRequest.getAnswers());
    }

    @Test
    @DisplayName("save() should save answers, calculate score, send audit event, and notify customer service successfully")
    void testSave_Success() {
        // Arrange
        when(scoringService.calculate(anyList())).thenReturn(scoreResponse);
        when(answerRepository.saveAll(anyList())).thenReturn(List.of());
        when(restTemplate.postForEntity(anyString(), any(HttpEntity.class), eq(String.class)))
                .thenReturn(new ResponseEntity<>("Success", HttpStatus.OK));

        // Act
        SaveResponse result = answerService.save(customerId, submitAnswersRequest);

        // Assert
        assertNotNull(result);
        assertEquals(customerId, result.getCustomerId());
        assertEquals(75, result.getTotalScore());
        assertEquals(riskProfileId, result.getRiskProfile().getRiskProfileId());
        assertEquals("Conservative", result.getRiskProfile().getRiskProfileName());

        // Verify repository save was called
        verify(answerRepository, times(1)).saveAll(customerAnswerListCaptor.capture());
        List<CustomerAnswer> savedAnswers = customerAnswerListCaptor.getValue();
        assertEquals(2, savedAnswers.size());
        assertEquals(customerId, savedAnswers.get(0).getIdCustomer());
        assertEquals(questionId1, savedAnswers.get(0).getIdQuestion());
        assertEquals(answerId1, savedAnswers.get(0).getIdAnswer());
        assertNotNull(savedAnswers.get(0).getCustomerAnswerId());

        // Verify scoring service was called
        verify(scoringService, times(1)).calculate(submitAnswersRequest.getAnswers());

        // Verify audit event was sent
        verify(auditEventProducer, times(1)).sendAuditEvent(
                eq("CRP_RESULT_SAVED"),
                eq(String.valueOf(customerId)),
                isNull(),
                eq("SUCCESS"),
                eq("CRP results saved")
        );

        // Verify REST call to customer service
        verify(restTemplate, times(1)).postForEntity(
                eq("http://localhost:8080/v1/user/risk-profile"),
                httpEntityCaptor.capture(),
                eq(String.class)
        );

        HttpEntity<String> capturedEntity = httpEntityCaptor.getValue();
        assertTrue(capturedEntity.getBody().contains(customerId.toString()));
        assertTrue(capturedEntity.getBody().contains(riskProfileId.toString()));
    }

    @Test
    @DisplayName("save() should handle REST call failure gracefully")
    void testSave_RestCallFailure() {
        // Arrange
        when(scoringService.calculate(anyList())).thenReturn(scoreResponse);
        when(answerRepository.saveAll(anyList())).thenReturn(List.of());
        when(restTemplate.postForEntity(anyString(), any(HttpEntity.class), eq(String.class)))
                .thenThrow(new RestClientException("Connection refused"));

        // Act
        SaveResponse result = answerService.save(customerId, submitAnswersRequest);

        // Assert - should still return successful response
        assertNotNull(result);
        assertEquals(customerId, result.getCustomerId());
        assertEquals(75, result.getTotalScore());
        assertEquals(riskProfileId, result.getRiskProfile().getRiskProfileId());

        // Verify all operations were attempted
        verify(answerRepository, times(1)).saveAll(anyList());
        verify(scoringService, times(1)).calculate(anyList());
        verify(auditEventProducer, times(1)).sendAuditEvent(anyString(), anyString(), any(), anyString(), anyString());
        verify(restTemplate, times(1)).postForEntity(anyString(), any(HttpEntity.class), eq(String.class));
    }

    @Test
    @DisplayName("save() should handle non-2xx HTTP response from customer service")
    void testSave_RestCallNon2xxResponse() {
        // Arrange
        when(scoringService.calculate(anyList())).thenReturn(scoreResponse);
        when(answerRepository.saveAll(anyList())).thenReturn(List.of());
        when(restTemplate.postForEntity(anyString(), any(HttpEntity.class), eq(String.class)))
                .thenReturn(new ResponseEntity<>("Error", HttpStatus.INTERNAL_SERVER_ERROR));

        // Act
        SaveResponse result = answerService.save(customerId, submitAnswersRequest);

        // Assert - should still return successful response
        assertNotNull(result);
        assertEquals(customerId, result.getCustomerId());
        assertEquals(75, result.getTotalScore());

        // Verify operations were called
        verify(answerRepository, times(1)).saveAll(anyList());
        verify(scoringService, times(1)).calculate(anyList());
        verify(auditEventProducer, times(1)).sendAuditEvent(anyString(), anyString(), any(), anyString(), anyString());
        verify(restTemplate, times(1)).postForEntity(anyString(), any(HttpEntity.class), eq(String.class));
    }

    @Test
    @DisplayName("save() should correctly map all answers to CustomerAnswer entities")
    void testSave_CorrectEntityMapping() {
        // Arrange
        when(scoringService.calculate(anyList())).thenReturn(scoreResponse);
        when(answerRepository.saveAll(anyList())).thenReturn(List.of());
        when(restTemplate.postForEntity(anyString(), any(HttpEntity.class), eq(String.class)))
                .thenReturn(new ResponseEntity<>("Success", HttpStatus.OK));

        // Act
        answerService.save(customerId, submitAnswersRequest);

        // Assert
        verify(answerRepository, times(1)).saveAll(customerAnswerListCaptor.capture());
        List<CustomerAnswer> savedAnswers = customerAnswerListCaptor.getValue();

        assertEquals(2, savedAnswers.size());

        // Verify first answer
        CustomerAnswer answer1 = savedAnswers.get(0);
        assertNotNull(answer1.getCustomerAnswerId());
        assertEquals(customerId, answer1.getIdCustomer());
        assertEquals(questionId1, answer1.getIdQuestion());
        assertEquals(answerId1, answer1.getIdAnswer());

        // Verify second answer
        CustomerAnswer answer2 = savedAnswers.get(1);
        assertNotNull(answer2.getCustomerAnswerId());
        assertEquals(customerId, answer2.getIdCustomer());
        assertEquals(questionId2, answer2.getIdQuestion());
        assertEquals(answerId2, answer2.getIdAnswer());
    }

    @Test
    @DisplayName("save() should use correct customer base URL from configuration")
    void testSave_UsesCorrectBaseUrl() {
        // Arrange
        String customBaseUrl = "http://custom-service:9090";
        ReflectionTestUtils.setField(answerService, "customerBaseUrl", customBaseUrl);

        when(scoringService.calculate(anyList())).thenReturn(scoreResponse);
        when(answerRepository.saveAll(anyList())).thenReturn(List.of());
        when(restTemplate.postForEntity(anyString(), any(HttpEntity.class), eq(String.class)))
                .thenReturn(new ResponseEntity<>("Success", HttpStatus.OK));

        // Act
        answerService.save(customerId, submitAnswersRequest);

        // Assert
        verify(restTemplate, times(1)).postForEntity(
                eq(customBaseUrl + "/v1/user/risk-profile"),
                any(HttpEntity.class),
                eq(String.class)
        );
    }

    @Test
    @DisplayName("validate() should pass correct answers list to scoring service")
    void testValidate_PassesCorrectAnswersList() {
        // Arrange
        when(scoringService.calculate(anyList())).thenReturn(scoreResponse);

        // Act
        answerService.validate(customerId, submitAnswersRequest);

        // Assert
        ArgumentCaptor<List<QA>> answersCaptor = ArgumentCaptor.forClass(List.class);
        verify(scoringService, times(1)).calculate(answersCaptor.capture());

        List<QA> capturedAnswers = answersCaptor.getValue();
        assertEquals(2, capturedAnswers.size());
        assertEquals(questionId1, capturedAnswers.get(0).getQuestionId());
        assertEquals(answerId1, capturedAnswers.get(0).getAnswerId());
        assertEquals(questionId2, capturedAnswers.get(1).getQuestionId());
        assertEquals(answerId2, capturedAnswers.get(1).getAnswerId());
    }

    @Test
    @DisplayName("save() should handle empty answers list")
    void testSave_EmptyAnswersList() {
        // Arrange
        SubmitAnswersRequest emptyRequest = new SubmitAnswersRequest(List.of());
        ScoreResponse emptyScoreResponse = ScoreResponse.builder()
                .totalScore(0)
                .riskProfile(riskProfile)
                .build();

        when(scoringService.calculate(anyList())).thenReturn(emptyScoreResponse);
        when(answerRepository.saveAll(anyList())).thenReturn(List.of());
        when(restTemplate.postForEntity(anyString(), any(HttpEntity.class), eq(String.class)))
                .thenReturn(new ResponseEntity<>("Success", HttpStatus.OK));

        // Act
        SaveResponse result = answerService.save(customerId, emptyRequest);

        // Assert
        assertNotNull(result);
        assertEquals(customerId, result.getCustomerId());
        assertEquals(0, result.getTotalScore());

        verify(answerRepository, times(1)).saveAll(customerAnswerListCaptor.capture());
        List<CustomerAnswer> savedAnswers = customerAnswerListCaptor.getValue();
        assertTrue(savedAnswers.isEmpty());
    }
}
