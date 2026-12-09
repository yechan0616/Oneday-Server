package app.yechan.oneday.domain.transaction.repository

import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository
import java.util.UUID

// Reads the subscription side of the link at the table level: transaction must not depend on subscription code.
@Repository
class PaymentLinks(
    private val jdbc: NamedParameterJdbcTemplate,
) {
    fun paymentIds(transactionIds: Collection<UUID>): Map<UUID, UUID> =
        if (transactionIds.isEmpty()) {
            emptyMap()
        } else {
            jdbc
                .query(
                    "select transaction_id, id from subscription_payment where transaction_id in (:ids)",
                    mapOf("ids" to transactionIds.toSet()),
                ) { rs, _ -> rs.getObject(1, UUID::class.java) to rs.getObject(2, UUID::class.java) }
                .toMap()
        }
}
