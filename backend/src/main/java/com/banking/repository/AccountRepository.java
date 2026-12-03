package com.banking.repository;

import com.banking.entity.Account;
import org.springframework.data.jpa.repository.JpaRepository;
import com.banking.entity.Account;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.List;

import java.util.Optional;

public interface AccountRepository extends JpaRepository<Account, Long> {
    boolean existsByAccountNumber(String accountNumber);
    boolean existsByIdAndCustomer_Id(Long id, Long customerId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Account a where a.id = :id")
    Optional<Account> findByIdForUpdate(@Param("id") Long id);
    Page<Account> findByStatus(Account.Status status, Pageable pageable);
    List<Account> findByCustomer_IdOrderByIdAsc(Long customerId);
    Optional<Account> findByAccountNumber(String accountNumber);

    long countByStatus(Account.Status status);

    @Query("select a.id from Account a where a.accountType = :type and a.status = :status")
    List<Long> findIdsByTypeAndStatus(@Param("type") Account.Type type,
                                      @Param("status") Account.Status status);

}



