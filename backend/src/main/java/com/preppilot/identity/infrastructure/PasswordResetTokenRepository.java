package com.preppilot.identity.infrastructure;

import com.preppilot.identity.domain.PasswordResetToken;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, String> {
    @Modifying
    @Query("delete from PasswordResetToken t where t.userId = :userId")
    int deleteAllFor(UUID userId);

    /** Returns 1 for exactly one caller, even when the same link is used twice at once. */
    @Modifying
    @Query("delete from PasswordResetToken t where t.tokenHash = :tokenHash")
    int consume(String tokenHash);
}
