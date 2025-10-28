package com.wms.crp.service;

import com.wms.crp.dto.CrpDtos.*;
import com.wms.crp.entity.MstAnswer;
import com.wms.crp.entity.MstQuestionnaire;
import com.wms.crp.repository.MstAnswerRepository;
import com.wms.crp.repository.MstQuestionnaireRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@DisplayName("QuestionService Unit Tests")
class QuestionServiceTest {

    @Mock
    private MstQuestionnaireRepository questionnaireRepository;

    @Mock
    private MstAnswerRepository answerRepository;

    @InjectMocks
    private QuestionService questionService;

    private UUID questionId1;
    private UUID questionId2;
    private UUID questionId3;
    private UUID answerId1;
    private UUID answerId2;
    private UUID answerId3;
    private UUID answerId4;
    private UUID answerId5;

    private MstQuestionnaire question1;
    private MstQuestionnaire question2;
    private MstQuestionnaire question3;

    private MstAnswer answer1;
    private MstAnswer answer2;
    private MstAnswer answer3;
    private MstAnswer answer4;
    private MstAnswer answer5;

    @BeforeEach
    void setUp() {
        // Initialize UUIDs
        questionId1 = UUID.randomUUID();
        questionId2 = UUID.randomUUID();
        questionId3 = UUID.randomUUID();
        answerId1 = UUID.randomUUID();
        answerId2 = UUID.randomUUID();
        answerId3 = UUID.randomUUID();
        answerId4 = UUID.randomUUID();
        answerId5 = UUID.randomUUID();

        // Create test questions
        question1 = MstQuestionnaire.builder()
                .questionId(questionId1)
                .questionText("What is your investment goal?")
                .seq(1)
                .isActive(true)
                .build();

        question2 = MstQuestionnaire.builder()
                .questionId(questionId2)
                .questionText("What is your risk tolerance?")
                .seq(2)
                .isActive(true)
                .build();

        question3 = MstQuestionnaire.builder()
                .questionId(questionId3)
                .questionText("What is your investment horizon?")
                .seq(3)
                .isActive(true)
                .build();

        // Create test answers for question 1
        answer1 = MstAnswer.builder()
                .answerId(answerId1)
                .idQuestion(questionId1)
                .answerText("Capital preservation")
                .scoreValue(1)
                .seq(1)
                .build();

        answer2 = MstAnswer.builder()
                .answerId(answerId2)
                .idQuestion(questionId1)
                .answerText("Growth")
                .scoreValue(3)
                .seq(2)
                .build();

        // Create test answers for question 2
        answer3 = MstAnswer.builder()
                .answerId(answerId3)
                .idQuestion(questionId2)
                .answerText("Low")
                .scoreValue(1)
                .seq(1)
                .build();

        answer4 = MstAnswer.builder()
                .answerId(answerId4)
                .idQuestion(questionId2)
                .answerText("Medium")
                .scoreValue(2)
                .seq(2)
                .build();

        answer5 = MstAnswer.builder()
                .answerId(answerId5)
                .idQuestion(questionId2)
                .answerText("High")
                .scoreValue(3)
                .seq(3)
                .build();
    }

    @Test
    @DisplayName("getActive() should return all active questions with their answers sorted correctly")
    void testGetActive_Success() {
        // Arrange
        List<MstQuestionnaire> questions = Arrays.asList(question1, question2, question3);
        List<MstAnswer> answers = Arrays.asList(answer1, answer2, answer3, answer4, answer5);

        when(questionnaireRepository.findAllByIsActiveTrueOrderBySeqAsc()).thenReturn(questions);
        when(answerRepository.findAllByIdQuestionIn(anyList())).thenReturn(answers);

        // Act
        QuestionListResponse result = questionService.getActive();

        // Assert
        assertNotNull(result);
        assertNotNull(result.getItems());
        assertEquals(3, result.getItems().size());

        // Verify first question
        QuestionItem item1 = result.getItems().get(0);
        assertEquals(questionId1, item1.getQuestionId());
        assertEquals("What is your investment goal?", item1.getQuestionText());
        assertEquals(1, item1.getSeq());
        assertEquals(2, item1.getAnswers().size());

        // Verify answers are sorted by seq
        assertEquals(answerId1, item1.getAnswers().get(0).getAnswerId());
        assertEquals("Capital preservation", item1.getAnswers().get(0).getAnswerText());
        assertEquals(1, item1.getAnswers().get(0).getSeq());

        assertEquals(answerId2, item1.getAnswers().get(1).getAnswerId());
        assertEquals("Growth", item1.getAnswers().get(1).getAnswerText());
        assertEquals(2, item1.getAnswers().get(1).getSeq());

        // Verify second question
        QuestionItem item2 = result.getItems().get(1);
        assertEquals(questionId2, item2.getQuestionId());
        assertEquals("What is your risk tolerance?", item2.getQuestionText());
        assertEquals(2, item2.getSeq());
        assertEquals(3, item2.getAnswers().size());

        // Verify answers are sorted by seq
        assertEquals(answerId3, item2.getAnswers().get(0).getAnswerId());
        assertEquals(answerId4, item2.getAnswers().get(1).getAnswerId());
        assertEquals(answerId5, item2.getAnswers().get(2).getAnswerId());

        // Verify third question (no answers)
        QuestionItem item3 = result.getItems().get(2);
        assertEquals(questionId3, item3.getQuestionId());
        assertEquals("What is your investment horizon?", item3.getQuestionText());
        assertEquals(3, item3.getSeq());
        assertTrue(item3.getAnswers().isEmpty());

        // Verify repository calls
        verify(questionnaireRepository, times(1)).findAllByIsActiveTrueOrderBySeqAsc();
        verify(answerRepository, times(1)).findAllByIdQuestionIn(anyList());
    }

    @Test
    @DisplayName("getActive() should return empty list when no active questions exist")
    void testGetActive_NoActiveQuestions() {
        // Arrange
        when(questionnaireRepository.findAllByIsActiveTrueOrderBySeqAsc()).thenReturn(List.of());

        // Act
        QuestionListResponse result = questionService.getActive();

        // Assert
        assertNotNull(result);
        assertNotNull(result.getItems());
        assertTrue(result.getItems().isEmpty());

        // Verify repository calls
        verify(questionnaireRepository, times(1)).findAllByIsActiveTrueOrderBySeqAsc();
        verify(answerRepository, never()).findAllByIdQuestionIn(anyList());
    }

    @Test
    @DisplayName("getActive() should handle questions without answers")
    void testGetActive_QuestionsWithoutAnswers() {
        // Arrange
        List<MstQuestionnaire> questions = Arrays.asList(question1, question2);
        when(questionnaireRepository.findAllByIsActiveTrueOrderBySeqAsc()).thenReturn(questions);
        when(answerRepository.findAllByIdQuestionIn(anyList())).thenReturn(List.of());

        // Act
        QuestionListResponse result = questionService.getActive();

        // Assert
        assertNotNull(result);
        assertEquals(2, result.getItems().size());

        // Both questions should have empty answer lists
        assertTrue(result.getItems().get(0).getAnswers().isEmpty());
        assertTrue(result.getItems().get(1).getAnswers().isEmpty());

        verify(questionnaireRepository, times(1)).findAllByIsActiveTrueOrderBySeqAsc();
        verify(answerRepository, times(1)).findAllByIdQuestionIn(anyList());
    }

    @Test
    @DisplayName("getActive() should correctly group answers by question")
    void testGetActive_AnswersGroupedByQuestion() {
        // Arrange
        List<MstQuestionnaire> questions = Arrays.asList(question1, question2);
        List<MstAnswer> answers = Arrays.asList(answer1, answer2, answer3, answer4, answer5);

        when(questionnaireRepository.findAllByIsActiveTrueOrderBySeqAsc()).thenReturn(questions);
        when(answerRepository.findAllByIdQuestionIn(anyList())).thenReturn(answers);

        // Act
        QuestionListResponse result = questionService.getActive();

        // Assert
        assertNotNull(result);
        assertEquals(2, result.getItems().size());

        // Question 1 should have 2 answers
        QuestionItem q1 = result.getItems().get(0);
        assertEquals(2, q1.getAnswers().size());
        assertTrue(q1.getAnswers().stream().allMatch(a -> 
            a.getAnswerId().equals(answerId1) || a.getAnswerId().equals(answerId2)));

        // Question 2 should have 3 answers
        QuestionItem q2 = result.getItems().get(1);
        assertEquals(3, q2.getAnswers().size());
        assertTrue(q2.getAnswers().stream().allMatch(a -> 
            a.getAnswerId().equals(answerId3) || 
            a.getAnswerId().equals(answerId4) || 
            a.getAnswerId().equals(answerId5)));
    }

    @Test
    @DisplayName("getActive() should maintain question order by seq")
    void testGetActive_QuestionsOrderedBySeq() {
        // Arrange - questions in random order
        MstQuestionnaire q1 = MstQuestionnaire.builder()
                .questionId(questionId1)
                .questionText("Question 3")
                .seq(3)
                .isActive(true)
                .build();

        MstQuestionnaire q2 = MstQuestionnaire.builder()
                .questionId(questionId2)
                .questionText("Question 1")
                .seq(1)
                .isActive(true)
                .build();

        MstQuestionnaire q3 = MstQuestionnaire.builder()
                .questionId(questionId3)
                .questionText("Question 2")
                .seq(2)
                .isActive(true)
                .build();

        // Repository returns them already sorted (as per method name)
        List<MstQuestionnaire> sortedQuestions = Arrays.asList(q2, q3, q1);

        when(questionnaireRepository.findAllByIsActiveTrueOrderBySeqAsc()).thenReturn(sortedQuestions);
        when(answerRepository.findAllByIdQuestionIn(anyList())).thenReturn(List.of());

        // Act
        QuestionListResponse result = questionService.getActive();

        // Assert
        assertNotNull(result);
        assertEquals(3, result.getItems().size());
        assertEquals(1, result.getItems().get(0).getSeq());
        assertEquals(2, result.getItems().get(1).getSeq());
        assertEquals(3, result.getItems().get(2).getSeq());
    }

    @Test
    @DisplayName("getActive() should sort answers by seq within each question")
    void testGetActive_AnswersSortedBySeq() {
        // Arrange - answers with different seq values
        MstAnswer a1 = MstAnswer.builder()
                .answerId(answerId1)
                .idQuestion(questionId1)
                .answerText("Answer 3")
                .seq(3)
                .build();

        MstAnswer a2 = MstAnswer.builder()
                .answerId(answerId2)
                .idQuestion(questionId1)
                .answerText("Answer 1")
                .seq(1)
                .build();

        MstAnswer a3 = MstAnswer.builder()
                .answerId(answerId3)
                .idQuestion(questionId1)
                .answerText("Answer 2")
                .seq(2)
                .build();

        List<MstQuestionnaire> questions = List.of(question1);
        List<MstAnswer> answers = Arrays.asList(a1, a2, a3);

        when(questionnaireRepository.findAllByIsActiveTrueOrderBySeqAsc()).thenReturn(questions);
        when(answerRepository.findAllByIdQuestionIn(anyList())).thenReturn(answers);

        // Act
        QuestionListResponse result = questionService.getActive();

        // Assert
        assertNotNull(result);
        assertEquals(1, result.getItems().size());
        
        List<AnswerItem> resultAnswers = result.getItems().get(0).getAnswers();
        assertEquals(3, resultAnswers.size());
        
        // Verify answers are sorted by seq
        assertEquals(1, resultAnswers.get(0).getSeq());
        assertEquals("Answer 1", resultAnswers.get(0).getAnswerText());
        
        assertEquals(2, resultAnswers.get(1).getSeq());
        assertEquals("Answer 2", resultAnswers.get(1).getAnswerText());
        
        assertEquals(3, resultAnswers.get(2).getSeq());
        assertEquals("Answer 3", resultAnswers.get(2).getAnswerText());
    }

    @Test
    @DisplayName("getActive() should handle single question with single answer")
    void testGetActive_SingleQuestionSingleAnswer() {
        // Arrange
        List<MstQuestionnaire> questions = List.of(question1);
        List<MstAnswer> answers = List.of(answer1);

        when(questionnaireRepository.findAllByIsActiveTrueOrderBySeqAsc()).thenReturn(questions);
        when(answerRepository.findAllByIdQuestionIn(anyList())).thenReturn(answers);

        // Act
        QuestionListResponse result = questionService.getActive();

        // Assert
        assertNotNull(result);
        assertEquals(1, result.getItems().size());
        
        QuestionItem item = result.getItems().get(0);
        assertEquals(questionId1, item.getQuestionId());
        assertEquals(1, item.getAnswers().size());
        assertEquals(answerId1, item.getAnswers().get(0).getAnswerId());

        verify(questionnaireRepository, times(1)).findAllByIsActiveTrueOrderBySeqAsc();
        verify(answerRepository, times(1)).findAllByIdQuestionIn(anyList());
    }

    @Test
    @DisplayName("getActive() should correctly map all question fields")
    void testGetActive_CorrectQuestionFieldMapping() {
        // Arrange
        List<MstQuestionnaire> questions = List.of(question1);
        when(questionnaireRepository.findAllByIsActiveTrueOrderBySeqAsc()).thenReturn(questions);
        when(answerRepository.findAllByIdQuestionIn(anyList())).thenReturn(List.of());

        // Act
        QuestionListResponse result = questionService.getActive();

        // Assert
        QuestionItem item = result.getItems().get(0);
        assertEquals(question1.getQuestionId(), item.getQuestionId());
        assertEquals(question1.getQuestionText(), item.getQuestionText());
        assertEquals(question1.getSeq(), item.getSeq());
    }

    @Test
    @DisplayName("getActive() should correctly map all answer fields")
    void testGetActive_CorrectAnswerFieldMapping() {
        // Arrange
        List<MstQuestionnaire> questions = List.of(question1);
        List<MstAnswer> answers = List.of(answer1);

        when(questionnaireRepository.findAllByIsActiveTrueOrderBySeqAsc()).thenReturn(questions);
        when(answerRepository.findAllByIdQuestionIn(anyList())).thenReturn(answers);

        // Act
        QuestionListResponse result = questionService.getActive();

        // Assert
        AnswerItem answerItem = result.getItems().get(0).getAnswers().get(0);
        assertEquals(answer1.getAnswerId(), answerItem.getAnswerId());
        assertEquals(answer1.getAnswerText(), answerItem.getAnswerText());
        assertEquals(answer1.getSeq(), answerItem.getSeq());
    }
}
