package com.wms.crp.service;

import com.wms.crp.dto.CrpDtos.RiskProfile;
import com.wms.crp.dto.CrpDtos.ScoreResponse;
import com.wms.crp.dto.request.QA;
import com.wms.crp.entity.MstAnswer;
import com.wms.crp.entity.MstRiskProfile;
import com.wms.crp.exception.BusinessException;
import com.wms.crp.repository.MstAnswerRepository;
import com.wms.crp.repository.MstRiskProfileRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("ScoringService Unit Tests")
class ScoringServiceTest {

    @Mock
    private MstAnswerRepository answerRepository;

    @Mock
    private MstRiskProfileRepository riskProfileRepository;

    @Mock
    private MessageSource messageSource;

    @InjectMocks
    private ScoringService scoringService;

    private UUID questionId1;
    private UUID questionId2;
    private UUID questionId3;
    private UUID answerId1;
    private UUID answerId2;
    private UUID answerId3;
    private UUID riskProfileId;

    private MstAnswer answer1;
    private MstAnswer answer2;
    private MstAnswer answer3;
    private MstRiskProfile conservativeProfile;
    private MstRiskProfile moderateProfile;
    private MstRiskProfile aggressiveProfile;

    @BeforeEach
    void setUp() {
        // Initialize UUIDs
        questionId1 = UUID.randomUUID();
        questionId2 = UUID.randomUUID();
        questionId3 = UUID.randomUUID();
        answerId1 = UUID.randomUUID();
        answerId2 = UUID.randomUUID();
        answerId3 = UUID.randomUUID();
        riskProfileId = UUID.randomUUID();

        // Create test answers
        answer1 = MstAnswer.builder()
                .answerId(answerId1)
                .idQuestion(questionId1)
                .answerText("Low risk")
                .scoreValue(10)
                .seq(1)
                .build();

        answer2 = MstAnswer.builder()
                .answerId(answerId2)
                .idQuestion(questionId2)
                .answerText("Medium risk")
                .scoreValue(20)
                .seq(1)
                .build();

        answer3 = MstAnswer.builder()
                .answerId(answerId3)
                .idQuestion(questionId3)
                .answerText("High risk")
                .scoreValue(30)
                .seq(1)
                .build();

        // Create test risk profiles
        conservativeProfile = MstRiskProfile.builder()
                .riskProfileId(UUID.randomUUID())
                .profileType("CONSERVATIVE")
                .scoreMin(0)
                .scoreMax(30)
                .build();

        moderateProfile = MstRiskProfile.builder()
                .riskProfileId(UUID.randomUUID())
                .profileType("MODERATE")
                .scoreMin(31)
                .scoreMax(60)
                .build();

        aggressiveProfile = MstRiskProfile.builder()
                .riskProfileId(UUID.randomUUID())
                .profileType("AGGRESSIVE")
                .scoreMin(61)
                .scoreMax(100)
                .build();
    }

    @Test
    @DisplayName("calculate() should successfully calculate score and return risk profile")
    void testCalculate_Success() {
        // Arrange
        List<QA> qaList = Arrays.asList(
                new QA(questionId1, answerId1),
                new QA(questionId2, answerId2),
                new QA(questionId3, answerId3)
        );

        List<MstAnswer> answers = Arrays.asList(answer1, answer2, answer3);
        int expectedScore = 60; // 10 + 20 + 30

        when(answerRepository.findAllById(anyCollection())).thenReturn(answers);
        when(riskProfileRepository.findByScoreMinLessThanEqualAndScoreMaxGreaterThanEqual(expectedScore, expectedScore))
                .thenReturn(Optional.of(moderateProfile));
        when(messageSource.getMessage(anyString(), any(), any(Locale.class)))
                .thenReturn("Moderate risk tolerance");

        // Act
        ScoreResponse result = scoringService.calculate(qaList);

        // Assert
        assertNotNull(result);
        assertEquals(expectedScore, result.getTotalScore());
        assertNotNull(result.getRiskProfile());
        assertEquals(moderateProfile.getRiskProfileId(), result.getRiskProfile().getRiskProfileId());
        assertEquals("MODERATE", result.getRiskProfile().getRiskProfileName());
        assertEquals("Moderate risk tolerance", result.getInsight());

        verify(answerRepository, times(1)).findAllById(anyCollection());
        verify(riskProfileRepository, times(1))
                .findByScoreMinLessThanEqualAndScoreMaxGreaterThanEqual(expectedScore, expectedScore);
        verify(messageSource, times(1)).getMessage(eq("RISK_INSIGHT_MODERATE"), any(), eq(LocaleContextHolder.getLocale()));
    }

    @Test
    @DisplayName("calculate() should throw BusinessException when answers list is null")
    void testCalculate_NullAnswersList() {
        // Act & Assert
        BusinessException exception = assertThrows(BusinessException.class, () -> {
            scoringService.calculate(null);
        });

        assertEquals("QUESTIONNAIRE_INCOMPLETE", exception.getMessageCode());
        verify(answerRepository, never()).findAllById(anyCollection());
        verify(riskProfileRepository, never()).findByScoreMinLessThanEqualAndScoreMaxGreaterThanEqual(anyInt(), anyInt());
    }

    @Test
    @DisplayName("calculate() should throw BusinessException when answers list is empty")
    void testCalculate_EmptyAnswersList() {
        // Act & Assert
        BusinessException exception = assertThrows(BusinessException.class, () -> {
            scoringService.calculate(List.of());
        });

        assertEquals("QUESTIONNAIRE_INCOMPLETE", exception.getMessageCode());
        verify(answerRepository, never()).findAllById(anyCollection());
        verify(riskProfileRepository, never()).findByScoreMinLessThanEqualAndScoreMaxGreaterThanEqual(anyInt(), anyInt());
    }

    @Test
    @DisplayName("calculate() should throw BusinessException when answer count doesn't match")
    void testCalculate_AnswerCountMismatch() {
        // Arrange
        List<QA> qaList = Arrays.asList(
                new QA(questionId1, answerId1),
                new QA(questionId2, answerId2),
                new QA(questionId3, answerId3)
        );

        // Only return 2 answers instead of 3
        List<MstAnswer> answers = Arrays.asList(answer1, answer2);

        when(answerRepository.findAllById(anyCollection())).thenReturn(answers);

        // Act & Assert
        BusinessException exception = assertThrows(BusinessException.class, () -> {
            scoringService.calculate(qaList);
        });

        assertEquals("ANSWER_INVALID", exception.getMessageCode());
        verify(answerRepository, times(1)).findAllById(anyCollection());
        verify(riskProfileRepository, never()).findByScoreMinLessThanEqualAndScoreMaxGreaterThanEqual(anyInt(), anyInt());
    }

    @Test
    @DisplayName("calculate() should throw BusinessException when answer doesn't match question")
    void testCalculate_AnswerQuestionMismatch() {
        // Arrange
        List<QA> qaList = Arrays.asList(
                new QA(questionId1, answerId1),
                new QA(questionId2, answerId2)
        );

        // Create answer with wrong question mapping
        MstAnswer wrongAnswer = MstAnswer.builder()
                .answerId(answerId2)
                .idQuestion(questionId3) // Wrong question ID
                .answerText("Wrong mapping")
                .scoreValue(20)
                .build();

        List<MstAnswer> answers = Arrays.asList(answer1, wrongAnswer);

        when(answerRepository.findAllById(anyCollection())).thenReturn(answers);

        // Act & Assert
        BusinessException exception = assertThrows(BusinessException.class, () -> {
            scoringService.calculate(qaList);
        });

        assertEquals("ANSWER_INVALID", exception.getMessageCode());
        verify(answerRepository, times(1)).findAllById(anyCollection());
        verify(riskProfileRepository, never()).findByScoreMinLessThanEqualAndScoreMaxGreaterThanEqual(anyInt(), anyInt());
    }

    @Test
    @DisplayName("calculate() should throw BusinessException when no risk profile found for score")
    void testCalculate_NoRiskProfileFound() {
        // Arrange
        List<QA> qaList = Arrays.asList(
                new QA(questionId1, answerId1),
                new QA(questionId2, answerId2)
        );

        List<MstAnswer> answers = Arrays.asList(answer1, answer2);
        int totalScore = 30;

        when(answerRepository.findAllById(anyCollection())).thenReturn(answers);
        when(riskProfileRepository.findByScoreMinLessThanEqualAndScoreMaxGreaterThanEqual(totalScore, totalScore))
                .thenReturn(Optional.empty());

        // Act & Assert
        BusinessException exception = assertThrows(BusinessException.class, () -> {
            scoringService.calculate(qaList);
        });

        assertEquals("ANSWER_INVALID", exception.getMessageCode());
        verify(answerRepository, times(1)).findAllById(anyCollection());
        verify(riskProfileRepository, times(1))
                .findByScoreMinLessThanEqualAndScoreMaxGreaterThanEqual(totalScore, totalScore);
    }

    @Test
    @DisplayName("calculate() should handle null score values as zero")
    void testCalculate_NullScoreValues() {
        // Arrange
        MstAnswer answerWithNullScore = MstAnswer.builder()
                .answerId(answerId1)
                .idQuestion(questionId1)
                .answerText("No score")
                .scoreValue(null) // Null score
                .build();

        List<QA> qaList = List.of(new QA(questionId1, answerId1));
        List<MstAnswer> answers = List.of(answerWithNullScore);

        when(answerRepository.findAllById(anyCollection())).thenReturn(answers);
        when(riskProfileRepository.findByScoreMinLessThanEqualAndScoreMaxGreaterThanEqual(0, 0))
                .thenReturn(Optional.of(conservativeProfile));
        when(messageSource.getMessage(anyString(), any(), any(Locale.class)))
                .thenReturn("Conservative risk tolerance");

        // Act
        ScoreResponse result = scoringService.calculate(qaList);

        // Assert
        assertNotNull(result);
        assertEquals(0, result.getTotalScore());
        verify(riskProfileRepository, times(1))
                .findByScoreMinLessThanEqualAndScoreMaxGreaterThanEqual(0, 0);
    }

    @Test
    @DisplayName("calculate() should correctly sum multiple answer scores")
    void testCalculate_CorrectScoreSummation() {
        // Arrange
        MstAnswer a1 = MstAnswer.builder()
                .answerId(answerId1)
                .idQuestion(questionId1)
                .scoreValue(15)
                .build();

        MstAnswer a2 = MstAnswer.builder()
                .answerId(answerId2)
                .idQuestion(questionId2)
                .scoreValue(25)
                .build();

        MstAnswer a3 = MstAnswer.builder()
                .answerId(answerId3)
                .idQuestion(questionId3)
                .scoreValue(35)
                .build();

        List<QA> qaList = Arrays.asList(
                new QA(questionId1, answerId1),
                new QA(questionId2, answerId2),
                new QA(questionId3, answerId3)
        );

        List<MstAnswer> answers = Arrays.asList(a1, a2, a3);
        int expectedTotal = 75; // 15 + 25 + 35

        when(answerRepository.findAllById(anyCollection())).thenReturn(answers);
        when(riskProfileRepository.findByScoreMinLessThanEqualAndScoreMaxGreaterThanEqual(expectedTotal, expectedTotal))
                .thenReturn(Optional.of(aggressiveProfile));
        when(messageSource.getMessage(anyString(), any(), any(Locale.class)))
                .thenReturn("Aggressive risk tolerance");

        // Act
        ScoreResponse result = scoringService.calculate(qaList);

        // Assert
        assertEquals(expectedTotal, result.getTotalScore());
        verify(riskProfileRepository, times(1))
                .findByScoreMinLessThanEqualAndScoreMaxGreaterThanEqual(expectedTotal, expectedTotal);
    }

    @Test
    @DisplayName("calculate() should map CONSERVATIVE profile type correctly")
    void testCalculate_ConservativeProfileMapping() {
        // Arrange
        List<QA> qaList = List.of(new QA(questionId1, answerId1));
        List<MstAnswer> answers = List.of(answer1);

        when(answerRepository.findAllById(anyCollection())).thenReturn(answers);
        when(riskProfileRepository.findByScoreMinLessThanEqualAndScoreMaxGreaterThanEqual(10, 10))
                .thenReturn(Optional.of(conservativeProfile));
        when(messageSource.getMessage(eq("RISK_INSIGHT_CONSERVATIVE"), any(), any(Locale.class)))
                .thenReturn("Conservative insight");

        // Act
        ScoreResponse result = scoringService.calculate(qaList);

        // Assert
        assertEquals("CONSERVATIVE", result.getRiskProfile().getRiskProfileName());
        assertEquals("Conservative insight", result.getInsight());
        verify(messageSource, times(1))
                .getMessage(eq("RISK_INSIGHT_CONSERVATIVE"), any(), any(Locale.class));
    }

    @Test
    @DisplayName("calculate() should map AGGRESSIVE profile type correctly")
    void testCalculate_AggressiveProfileMapping() {
        // Arrange
        MstAnswer highScoreAnswer = MstAnswer.builder()
                .answerId(answerId1)
                .idQuestion(questionId1)
                .scoreValue(70)
                .build();

        List<QA> qaList = List.of(new QA(questionId1, answerId1));
        List<MstAnswer> answers = List.of(highScoreAnswer);

        when(answerRepository.findAllById(anyCollection())).thenReturn(answers);
        when(riskProfileRepository.findByScoreMinLessThanEqualAndScoreMaxGreaterThanEqual(70, 70))
                .thenReturn(Optional.of(aggressiveProfile));
        when(messageSource.getMessage(eq("RISK_INSIGHT_AGGRESSIVE"), any(), any(Locale.class)))
                .thenReturn("Aggressive insight");

        // Act
        ScoreResponse result = scoringService.calculate(qaList);

        // Assert
        assertEquals("AGGRESSIVE", result.getRiskProfile().getRiskProfileName());
        assertEquals("Aggressive insight", result.getInsight());
        verify(messageSource, times(1))
                .getMessage(eq("RISK_INSIGHT_AGGRESSIVE"), any(), any(Locale.class));
    }

    @Test
    @DisplayName("calculate() should handle duplicate question IDs by keeping first answer")
    void testCalculate_DuplicateQuestionIds() {
        // Arrange - same question ID with different answers
        List<QA> qaList = Arrays.asList(
                new QA(questionId1, answerId1),
                new QA(questionId1, answerId2) // Duplicate question, should be ignored
        );

        List<MstAnswer> answers = List.of(answer1); // Only first answer

        when(answerRepository.findAllById(anyCollection())).thenReturn(answers);
        when(riskProfileRepository.findByScoreMinLessThanEqualAndScoreMaxGreaterThanEqual(10, 10))
                .thenReturn(Optional.of(conservativeProfile));
        when(messageSource.getMessage(anyString(), any(), any(Locale.class)))
                .thenReturn("Conservative insight");

        // Act
        ScoreResponse result = scoringService.calculate(qaList);

        // Assert
        assertNotNull(result);
        assertEquals(10, result.getTotalScore());
    }

    @Test
    @DisplayName("calculate() should use LocaleContextHolder for message source")
    void testCalculate_UsesLocaleContextHolder() {
        // Arrange
        List<QA> qaList = List.of(new QA(questionId1, answerId1));
        List<MstAnswer> answers = List.of(answer1);

        when(answerRepository.findAllById(anyCollection())).thenReturn(answers);
        when(riskProfileRepository.findByScoreMinLessThanEqualAndScoreMaxGreaterThanEqual(10, 10))
                .thenReturn(Optional.of(conservativeProfile));
        when(messageSource.getMessage(anyString(), any(), any(Locale.class)))
                .thenReturn("Localized insight");

        // Act
        scoringService.calculate(qaList);

        // Assert
        verify(messageSource, times(1))
                .getMessage(anyString(), any(), eq(LocaleContextHolder.getLocale()));
    }

    @Test
    @DisplayName("calculate() should handle single answer correctly")
    void testCalculate_SingleAnswer() {
        // Arrange
        List<QA> qaList = List.of(new QA(questionId1, answerId1));
        List<MstAnswer> answers = List.of(answer1);

        when(answerRepository.findAllById(anyCollection())).thenReturn(answers);
        when(riskProfileRepository.findByScoreMinLessThanEqualAndScoreMaxGreaterThanEqual(10, 10))
                .thenReturn(Optional.of(conservativeProfile));
        when(messageSource.getMessage(anyString(), any(), any(Locale.class)))
                .thenReturn("Conservative insight");

        // Act
        ScoreResponse result = scoringService.calculate(qaList);

        // Assert
        assertNotNull(result);
        assertEquals(10, result.getTotalScore());
        assertEquals(conservativeProfile.getRiskProfileId(), result.getRiskProfile().getRiskProfileId());
    }
}
