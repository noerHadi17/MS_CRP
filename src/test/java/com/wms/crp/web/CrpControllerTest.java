package com.wms.crp.web;

import com.wms.crp.dto.CrpDtos.*;
import com.wms.crp.dto.request.QA;
import com.wms.crp.dto.request.SubmitAnswersRequest;
import com.wms.crp.service.AnswerService;
import com.wms.crp.service.QuestionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("CrpController Unit Tests")
class CrpControllerTest {

    @Mock
    private QuestionService questionService;

    @Mock
    private AnswerService answerService;

    @Mock
    private MessageSource messageSource;

    @InjectMocks
    private CrpController crpController;

    private UUID userId;
    private UUID questionId1;
    private UUID questionId2;
    private UUID answerId1;
    private UUID answerId2;
    private UUID riskProfileId;
    private Locale locale;

    @BeforeEach
    void setUp() {
        userId = UUID.randomUUID();
        questionId1 = UUID.randomUUID();
        questionId2 = UUID.randomUUID();
        answerId1 = UUID.randomUUID();
        answerId2 = UUID.randomUUID();
        riskProfileId = UUID.randomUUID();
        locale = Locale.ENGLISH;
    }

    @Test
    @DisplayName("questions() should return question list successfully")
    void testQuestions_Success() {
        // Arrange
        QuestionItem question1 = QuestionItem.builder()
                .questionId(questionId1)
                .questionText("What is your risk tolerance?")
                .seq(1)
                .answers(Arrays.asList(
                        AnswerItem.builder().answerId(answerId1).answerText("Low").seq(1).build(),
                        AnswerItem.builder().answerId(answerId2).answerText("High").seq(2).build()
                ))
                .build();

        QuestionListResponse serviceResponse = QuestionListResponse.builder()
                .items(List.of(question1))
                .build();

        when(questionService.getActive()).thenReturn(serviceResponse);
        when(messageSource.getMessage(eq("QUESTION_LIST_RETRIEVED"), isNull(), eq(locale)))
                .thenReturn("Questions retrieved successfully");

        // Act
        ResponseEntity<ResponseWrapper<QuestionListResponse>> result = crpController.questions(locale);

        // Assert
        assertNotNull(result);
        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertNotNull(result.getBody());
        assertTrue(result.getBody().isSuccess());
        assertNotNull(result.getBody().getData());
        assertEquals(1, result.getBody().getData().getItems().size());
        assertEquals(questionId1, result.getBody().getData().getItems().get(0).getQuestionId());
        assertEquals("What is your risk tolerance?", result.getBody().getData().getItems().get(0).getQuestionText());
        assertEquals(1, result.getBody().getData().getItems().get(0).getSeq());
        assertEquals(2, result.getBody().getData().getItems().get(0).getAnswers().size());
        assertEquals("QUESTION_LIST_RETRIEVED", result.getBody().getMessageCodes().get(0));
        assertEquals("Questions retrieved successfully", result.getBody().getMessages().get(0));

        verify(questionService, times(1)).getActive();
        verify(messageSource, times(1)).getMessage(eq("QUESTION_LIST_RETRIEVED"), isNull(), eq(locale));
    }

    @Test
    @DisplayName("questions() should return empty list when no questions available")
    void testQuestions_EmptyList() {
        // Arrange
        QuestionListResponse serviceResponse = QuestionListResponse.builder()
                .items(List.of())
                .build();

        when(questionService.getActive()).thenReturn(serviceResponse);
        when(messageSource.getMessage(eq("QUESTION_LIST_RETRIEVED"), isNull(), eq(locale)))
                .thenReturn("Questions retrieved successfully");

        // Act
        ResponseEntity<ResponseWrapper<QuestionListResponse>> result = crpController.questions(locale);

        // Assert
        assertNotNull(result);
        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertNotNull(result.getBody());
        assertTrue(result.getBody().isSuccess());
        assertEquals(0, result.getBody().getData().getItems().size());

        verify(questionService, times(1)).getActive();
        verify(messageSource, times(1)).getMessage(eq("QUESTION_LIST_RETRIEVED"), isNull(), eq(locale));
    }

    @Test
    @DisplayName("validate() should validate answers successfully")
    void testValidate_Success() {
        // Arrange
        SubmitAnswersRequest request = new SubmitAnswersRequest(Arrays.asList(
                new QA(questionId1, answerId1),
                new QA(questionId2, answerId2)
        ));

        RiskProfile riskProfile = RiskProfile.builder()
                .riskProfileId(riskProfileId)
                .riskProfileName("MODERATE")
                .build();

        ScoreResponse scoreResponse = ScoreResponse.builder()
                .totalScore(50)
                .riskProfile(riskProfile)
                .insight("Moderate risk tolerance")
                .build();

        when(answerService.validate(eq(userId), any(SubmitAnswersRequest.class))).thenReturn(scoreResponse);
        when(messageSource.getMessage(eq("QUESTIONNAIRE_PREVIEW_SUCCESS"), isNull(), eq(locale)))
                .thenReturn("Validation successful");

        // Act
        ResponseEntity<ResponseWrapper<ScoreResponse>> result = crpController.validate(userId, request, locale);

        // Assert
        assertNotNull(result);
        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertNotNull(result.getBody());
        assertTrue(result.getBody().isSuccess());
        assertNotNull(result.getBody().getData());
        assertEquals(50, result.getBody().getData().getTotalScore());
        assertEquals(riskProfileId, result.getBody().getData().getRiskProfile().getRiskProfileId());
        assertEquals("MODERATE", result.getBody().getData().getRiskProfile().getRiskProfileName());
        assertEquals("Moderate risk tolerance", result.getBody().getData().getInsight());
        assertEquals("QUESTIONNAIRE_PREVIEW_SUCCESS", result.getBody().getMessageCodes().get(0));
        assertEquals("Validation successful", result.getBody().getMessages().get(0));

        verify(answerService, times(1)).validate(eq(userId), any(SubmitAnswersRequest.class));
        verify(messageSource, times(1)).getMessage(eq("QUESTIONNAIRE_PREVIEW_SUCCESS"), isNull(), eq(locale));
    }

    @Test
    @DisplayName("save() should save answers successfully")
    void testSave_Success() {
        // Arrange
        SubmitAnswersRequest request = new SubmitAnswersRequest(Arrays.asList(
                new QA(questionId1, answerId1),
                new QA(questionId2, answerId2)
        ));

        RiskProfile riskProfile = RiskProfile.builder()
                .riskProfileId(riskProfileId)
                .riskProfileName("CONSERVATIVE")
                .build();

        SaveResponse saveResponse = SaveResponse.builder()
                .customerId(userId)
                .totalScore(30)
                .riskProfile(riskProfile)
                .build();

        when(answerService.save(eq(userId), any(SubmitAnswersRequest.class))).thenReturn(saveResponse);
        when(messageSource.getMessage(eq("QUESTIONNAIRE_SUBMIT_SUCCESS"), isNull(), eq(locale)))
                .thenReturn("Answers saved successfully");

        // Act
        ResponseEntity<ResponseWrapper<SaveResponse>> result = crpController.save(userId, request, locale);

        // Assert
        assertNotNull(result);
        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertNotNull(result.getBody());
        assertTrue(result.getBody().isSuccess());
        assertNotNull(result.getBody().getData());
        assertEquals(userId, result.getBody().getData().getCustomerId());
        assertEquals(30, result.getBody().getData().getTotalScore());
        assertEquals(riskProfileId, result.getBody().getData().getRiskProfile().getRiskProfileId());
        assertEquals("CONSERVATIVE", result.getBody().getData().getRiskProfile().getRiskProfileName());
        assertEquals("QUESTIONNAIRE_SUBMIT_SUCCESS", result.getBody().getMessageCodes().get(0));
        assertEquals("Answers saved successfully", result.getBody().getMessages().get(0));

        verify(answerService, times(1)).save(eq(userId), any(SubmitAnswersRequest.class));
        verify(messageSource, times(1)).getMessage(eq("QUESTIONNAIRE_SUBMIT_SUCCESS"), isNull(), eq(locale));
    }

    @Test
    @DisplayName("validate() should handle single answer")
    void testValidate_SingleAnswer() {
        // Arrange
        SubmitAnswersRequest request = new SubmitAnswersRequest(List.of(
                new QA(questionId1, answerId1)
        ));

        RiskProfile riskProfile = RiskProfile.builder()
                .riskProfileId(riskProfileId)
                .riskProfileName("CONSERVATIVE")
                .build();

        ScoreResponse scoreResponse = ScoreResponse.builder()
                .totalScore(10)
                .riskProfile(riskProfile)
                .insight("Conservative risk tolerance")
                .build();

        when(answerService.validate(eq(userId), any(SubmitAnswersRequest.class))).thenReturn(scoreResponse);
        when(messageSource.getMessage(eq("QUESTIONNAIRE_PREVIEW_SUCCESS"), isNull(), eq(locale)))
                .thenReturn("Validation successful");

        // Act
        ResponseEntity<ResponseWrapper<ScoreResponse>> result = crpController.validate(userId, request, locale);

        // Assert
        assertNotNull(result);
        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertTrue(result.getBody().isSuccess());
        assertEquals(10, result.getBody().getData().getTotalScore());
        assertEquals("CONSERVATIVE", result.getBody().getData().getRiskProfile().getRiskProfileName());

        verify(answerService, times(1)).validate(eq(userId), any(SubmitAnswersRequest.class));
    }

    @Test
    @DisplayName("save() should handle multiple answers")
    void testSave_MultipleAnswers() {
        // Arrange
        SubmitAnswersRequest request = new SubmitAnswersRequest(Arrays.asList(
                new QA(questionId1, answerId1),
                new QA(questionId2, answerId2),
                new QA(UUID.randomUUID(), UUID.randomUUID())
        ));

        RiskProfile riskProfile = RiskProfile.builder()
                .riskProfileId(riskProfileId)
                .riskProfileName("AGGRESSIVE")
                .build();

        SaveResponse saveResponse = SaveResponse.builder()
                .customerId(userId)
                .totalScore(80)
                .riskProfile(riskProfile)
                .build();

        when(answerService.save(eq(userId), any(SubmitAnswersRequest.class))).thenReturn(saveResponse);
        when(messageSource.getMessage(eq("QUESTIONNAIRE_SUBMIT_SUCCESS"), isNull(), eq(locale)))
                .thenReturn("Answers saved successfully");

        // Act
        ResponseEntity<ResponseWrapper<SaveResponse>> result = crpController.save(userId, request, locale);

        // Assert
        assertNotNull(result);
        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertTrue(result.getBody().isSuccess());
        assertEquals(80, result.getBody().getData().getTotalScore());
        assertEquals("AGGRESSIVE", result.getBody().getData().getRiskProfile().getRiskProfileName());

        verify(answerService, times(1)).save(eq(userId), any(SubmitAnswersRequest.class));
    }

    @Test
    @DisplayName("questions() should use correct locale for message source")
    void testQuestions_UsesLocale() {
        // Arrange
        Locale indonesianLocale = new Locale("id", "ID");
        QuestionListResponse serviceResponse = QuestionListResponse.builder()
                .items(List.of())
                .build();

        when(questionService.getActive()).thenReturn(serviceResponse);
        when(messageSource.getMessage(eq("QUESTION_LIST_RETRIEVED"), isNull(), eq(indonesianLocale)))
                .thenReturn("Pertanyaan berhasil diambil");

        // Act
        ResponseEntity<ResponseWrapper<QuestionListResponse>> result = crpController.questions(indonesianLocale);

        // Assert
        assertNotNull(result);
        assertEquals(HttpStatus.OK, result.getStatusCode());
        assertTrue(result.getBody().isSuccess());
        assertEquals("Pertanyaan berhasil diambil", result.getBody().getMessages().get(0));

        verify(messageSource, times(1)).getMessage(eq("QUESTION_LIST_RETRIEVED"), isNull(), eq(indonesianLocale));
    }

    @Test
    @DisplayName("validate() should return correct response wrapper structure")
    void testValidate_ResponseWrapperStructure() {
        // Arrange
        SubmitAnswersRequest request = new SubmitAnswersRequest(List.of(
                new QA(questionId1, answerId1)
        ));

        RiskProfile riskProfile = RiskProfile.builder()
                .riskProfileId(riskProfileId)
                .riskProfileName("MODERATE")
                .build();

        ScoreResponse scoreResponse = ScoreResponse.builder()
                .totalScore(45)
                .riskProfile(riskProfile)
                .insight("Moderate insight")
                .build();

        when(answerService.validate(eq(userId), any(SubmitAnswersRequest.class))).thenReturn(scoreResponse);
        when(messageSource.getMessage(eq("QUESTIONNAIRE_PREVIEW_SUCCESS"), isNull(), eq(locale)))
                .thenReturn("Success message");

        // Act
        ResponseEntity<ResponseWrapper<ScoreResponse>> result = crpController.validate(userId, request, locale);

        // Assert
        assertNotNull(result.getBody());
        assertTrue(result.getBody().isSuccess());
        assertNotNull(result.getBody().getData());
        assertNotNull(result.getBody().getMessages());
        assertNotNull(result.getBody().getMessageCodes());
        assertEquals(1, result.getBody().getMessages().size());
        assertEquals(1, result.getBody().getMessageCodes().size());
    }

    @Test
    @DisplayName("save() should return correct response wrapper structure")
    void testSave_ResponseWrapperStructure() {
        // Arrange
        SubmitAnswersRequest request = new SubmitAnswersRequest(List.of(
                new QA(questionId1, answerId1)
        ));

        RiskProfile riskProfile = RiskProfile.builder()
                .riskProfileId(riskProfileId)
                .riskProfileName("CONSERVATIVE")
                .build();

        SaveResponse saveResponse = SaveResponse.builder()
                .customerId(userId)
                .totalScore(20)
                .riskProfile(riskProfile)
                .build();

        when(answerService.save(eq(userId), any(SubmitAnswersRequest.class))).thenReturn(saveResponse);
        when(messageSource.getMessage(eq("QUESTIONNAIRE_SUBMIT_SUCCESS"), isNull(), eq(locale)))
                .thenReturn("Save success message");

        // Act
        ResponseEntity<ResponseWrapper<SaveResponse>> result = crpController.save(userId, request, locale);

        // Assert
        assertNotNull(result.getBody());
        assertTrue(result.getBody().isSuccess());
        assertNotNull(result.getBody().getData());
        assertNotNull(result.getBody().getMessages());
        assertNotNull(result.getBody().getMessageCodes());
        assertEquals(1, result.getBody().getMessages().size());
        assertEquals(1, result.getBody().getMessageCodes().size());
    }
}

