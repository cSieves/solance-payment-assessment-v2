package com.solance.assessment.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.solance.assessment.domain.SupportedCurrency;
import com.solance.assessment.domain.Transaction;
import com.solance.assessment.domain.TransactionStatus;
import com.solance.assessment.exception.ErrorCode;
import com.solance.assessment.exception.PaymentException;
import com.solance.assessment.repository.TransactionRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

class TransactionServiceTest {

  private static final UUID CLIENT_ID = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");

  private TransactionService transactionService;
  private TransactionRepository transactionRepository;

  @BeforeEach
  void setUp() {
    transactionRepository = new TransactionRepository();
    transactionService = new TransactionService(transactionRepository);
  }

  private Transaction savedTransaction(TransactionStatus status) {
    Transaction tx = Transaction.builder()
        .id(UUID.randomUUID())
        .clientId(CLIENT_ID)
        .amount(new BigDecimal("5000"))
        .currency(SupportedCurrency.EUR)
        .status(status)
        .createdAt(Instant.now())
        .build();
    transactionRepository.save(tx);
    return tx;
  }

  @Nested
  @DisplayName("Valid transitions")
  class ValidTransitions {

    @Test
    @DisplayName("should transition PENDING_APPROVAL to SUBMITTED")
    void shouldTransitionPendingToSubmitted() {
      Transaction tx = savedTransaction(TransactionStatus.PENDING_APPROVAL);

      Transaction updated = transactionService.progressTransaction(tx.getId(), TransactionStatus.SUBMITTED);

      assertThat(updated.getStatus()).isEqualTo(TransactionStatus.SUBMITTED);
      assertThat(updated.getUpdatedAt()).isNotNull();
    }

    @Test
    @DisplayName("should transition PENDING_APPROVAL to CANCELLED")
    void shouldTransitionPendingToCancelled() {
      Transaction tx = savedTransaction(TransactionStatus.PENDING_APPROVAL);

      Transaction updated = transactionService.progressTransaction(tx.getId(), TransactionStatus.CANCELLED);

      assertThat(updated.getStatus()).isEqualTo(TransactionStatus.CANCELLED);
      assertThat(updated.getUpdatedAt()).isNotNull();
    }

    @Test
    @DisplayName("should transition SUBMITTED to PROCESSING")
    void shouldTransitionSubmittedToProcessing() {
      Transaction tx = savedTransaction(TransactionStatus.SUBMITTED);

      Transaction updated = transactionService.progressTransaction(tx.getId(), TransactionStatus.PROCESSING);

      assertThat(updated.getStatus()).isEqualTo(TransactionStatus.PROCESSING);
      assertThat(updated.getUpdatedAt()).isNotNull();
    }

    @Test
    @DisplayName("should transition PROCESSING to COMPLETED")
    void shouldTransitionProcessingToCompleted() {
      Transaction tx = savedTransaction(TransactionStatus.PROCESSING);

      Transaction updated = transactionService.progressTransaction(tx.getId(), TransactionStatus.COMPLETED);

      assertThat(updated.getStatus()).isEqualTo(TransactionStatus.COMPLETED);
    }

    @Test
    @DisplayName("should transition PROCESSING to FAILED")
    void shouldTransitionProcessingToFailed() {
      Transaction tx = savedTransaction(TransactionStatus.PROCESSING);

      Transaction updated = transactionService.progressTransaction(tx.getId(), TransactionStatus.FAILED);

      assertThat(updated.getStatus()).isEqualTo(TransactionStatus.FAILED);
    }

    @Test
    @DisplayName("should set updatedAt on transition")
    void shouldSetUpdatedAt() {
      Transaction tx = savedTransaction(TransactionStatus.PENDING_APPROVAL);
      Instant before = Instant.now();

      Transaction updated = transactionService.progressTransaction(tx.getId(), TransactionStatus.SUBMITTED);

      assertThat(updated.getUpdatedAt()).isBetween(before, Instant.now());
    }
  }

  @Nested
  @DisplayName("Invalid transitions")
  class InvalidTransitions {

    @Test
    @DisplayName("should reject SUBMITTED to PENDING_APPROVAL")
    void shouldRejectSubmittedToPending() {
      Transaction tx = savedTransaction(TransactionStatus.SUBMITTED);

      assertThatThrownBy(() -> transactionService.progressTransaction(tx.getId(), TransactionStatus.PENDING_APPROVAL))
          .isInstanceOf(PaymentException.class)
          .satisfies(ex -> assertThat(((PaymentException) ex).getErrorCode())
              .isEqualTo(ErrorCode.INVALID_STATUS_TRANSITION));
    }

    @Test
    @DisplayName("should reject transition out of COMPLETED")
    void shouldRejectTransitionFromCompleted() {
      Transaction tx = savedTransaction(TransactionStatus.COMPLETED);

      assertThatThrownBy(() -> transactionService.progressTransaction(tx.getId(), TransactionStatus.PROCESSING))
          .isInstanceOf(PaymentException.class)
          .satisfies(ex -> assertThat(((PaymentException) ex).getErrorCode())
              .isEqualTo(ErrorCode.INVALID_STATUS_TRANSITION));
    }

    @Test
    @DisplayName("should reject transition out of FAILED")
    void shouldRejectTransitionFromFailed() {
      Transaction tx = savedTransaction(TransactionStatus.FAILED);

      assertThatThrownBy(() -> transactionService.progressTransaction(tx.getId(), TransactionStatus.PROCESSING))
          .isInstanceOf(PaymentException.class)
          .satisfies(ex -> assertThat(((PaymentException) ex).getErrorCode())
              .isEqualTo(ErrorCode.INVALID_STATUS_TRANSITION));
    }

    @Test
    @DisplayName("should reject transition out of CANCELLED")
    void shouldRejectTransitionFromCancelled() {
      Transaction tx = savedTransaction(TransactionStatus.CANCELLED);

      assertThatThrownBy(() -> transactionService.progressTransaction(tx.getId(), TransactionStatus.SUBMITTED))
          .isInstanceOf(PaymentException.class)
          .satisfies(ex -> assertThat(((PaymentException) ex).getErrorCode())
              .isEqualTo(ErrorCode.INVALID_STATUS_TRANSITION));
    }
  }

  @Nested
  @DisplayName("Error handling")
  class ErrorHandling {

    @Test
    @DisplayName("should throw TRANSACTION_NOT_FOUND for unknown ID")
    void shouldThrowForUnknownTransaction() {
      assertThatThrownBy(() -> transactionService.progressTransaction(UUID.randomUUID(), TransactionStatus.SUBMITTED))
          .isInstanceOf(PaymentException.class)
          .satisfies(ex -> assertThat(((PaymentException) ex).getErrorCode())
              .isEqualTo(ErrorCode.TRANSACTION_NOT_FOUND));
    }
  }
}
