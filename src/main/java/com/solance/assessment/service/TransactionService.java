package com.solance.assessment.service;

import com.solance.assessment.domain.Transaction;
import com.solance.assessment.domain.TransactionStatus;
import com.solance.assessment.exception.ErrorCode;
import com.solance.assessment.exception.PaymentException;
import com.solance.assessment.repository.TransactionRepository;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class TransactionService {

  private static final java.util.Map<com.solance.assessment.domain.TransactionStatus, java.util.Set<com.solance.assessment.domain.TransactionStatus>> ALLOWED_TRANSITIONS = java.util.Map.of(
          TransactionStatus.PENDING_APPROVAL, java.util.Set.of(TransactionStatus.SUBMITTED, TransactionStatus.CANCELLED),
          TransactionStatus.SUBMITTED,        java.util.Set.of(TransactionStatus.PROCESSING),
          TransactionStatus.PROCESSING,       java.util.Set.of(TransactionStatus.COMPLETED, TransactionStatus.FAILED)
  );

  private final TransactionRepository transactionRepository;

  public TransactionService(TransactionRepository transactionRepository) {
    this.transactionRepository = transactionRepository;
  }

  public Optional<Transaction> getTransaction(UUID transactionId) {
    return transactionRepository.findById(transactionId);
  }

  public List<Transaction> getTransactionsByClientId(UUID clientId) {
    return transactionRepository.findByClientId(clientId);
  }

  /**
   * Progress a transaction to a new status.
   *
   * <p>Valid transitions:
   *
   * <ul>
   *   <li>PENDING_APPROVAL -> SUBMITTED
   *   <li>PENDING_APPROVAL -> CANCELLED
   *   <li>SUBMITTED -> PROCESSING
   *   <li>PROCESSING -> COMPLETED
   *   <li>PROCESSING -> FAILED
   * </ul>
   *
   * @param transactionId the transaction to update
   * @param newStatus the target status
   * @return the updated transaction
   * @throws PaymentException with TRANSACTION_NOT_FOUND if the transaction does not exist
   * @throws PaymentException with INVALID_STATUS_TRANSITION if the transition is not allowed
   */
  public Transaction progressTransaction(UUID transactionId, TransactionStatus newStatus) {
    Optional<Transaction> transaction = getTransaction(transactionId);

    if(transaction.isEmpty()){
      throw new com.solance.assessment.exception.PaymentException(com.solance.assessment.exception.ErrorCode.TRANSACTION_NOT_FOUND, "Transaction not found");
    }

    Transaction tx = transaction.get();

    java.util.Set<com.solance.assessment.domain.TransactionStatus> allowed = ALLOWED_TRANSITIONS.getOrDefault(tx.getStatus(), java.util.Set.of());
    if (!allowed.contains(newStatus)) {
      throw new PaymentException(ErrorCode.INVALID_STATUS_TRANSITION, "Invalid State Transition");
    }

    tx.setStatus(newStatus);
    tx.setUpdatedAt(java.time.Instant.now());

    transactionRepository.save(tx);
    return tx;
  }
}
