package app.yechan.oneday.domain.subscription.service

import app.yechan.oneday.domain.category.dto.CategoryResponse
import app.yechan.oneday.domain.category.dto.CategoryType
import app.yechan.oneday.domain.category.service.Categories
import app.yechan.oneday.domain.subscription.dto.BillingCycle
import app.yechan.oneday.domain.subscription.dto.SubscriptionCategory
import app.yechan.oneday.domain.subscription.dto.SubscriptionDraft
import app.yechan.oneday.domain.subscription.dto.SubscriptionResponse
import app.yechan.oneday.domain.subscription.dto.SubscriptionSummaryResponse
import app.yechan.oneday.domain.subscription.entity.Subscription
import app.yechan.oneday.domain.subscription.entity.SubscriptionPlan
import app.yechan.oneday.domain.subscription.exception.SubscriptionErrorCode
import app.yechan.oneday.domain.subscription.repository.SubscriptionPaymentRepository
import app.yechan.oneday.domain.subscription.repository.SubscriptionRepository
import app.yechan.oneday.global.common.time.todayInSeoul
import app.yechan.oneday.global.error.BusinessException
import app.yechan.oneday.global.error.CommonErrorCode
import app.yechan.oneday.global.error.FieldViolation
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

@Service
class Subscriptions(
    private val subscriptions: SubscriptionRepository,
    private val payments: SubscriptionPaymentRepository,
    private val categories: Categories,
    private val billing: SubscriptionBilling,
    private val clock: Clock,
) {
    @Transactional(readOnly = true)
    fun list(userId: UUID): List<SubscriptionResponse> {
        val found = subscriptions.findAllByUserId(userId)
        val byId = categories.find(userId, found.map { it.categoryId })
        return found
            .map { it.toResponse(checkNotNull(byId[it.categoryId])) }
            .sortedWith(compareBy(nullsLast()) { it: SubscriptionResponse -> it.nextBillingDate }.thenBy { it.name })
    }

    @Transactional(readOnly = true)
    fun get(
        userId: UUID,
        id: UUID,
    ): SubscriptionResponse {
        val subscription = require(userId, id)
        return subscription.toResponse(categories.get(userId, subscription.categoryId))
    }

    @Transactional
    fun create(
        userId: UUID,
        draft: SubscriptionDraft,
    ): SubscriptionResponse {
        if (subscriptions.countByUserId(userId) >= MAX_PER_USER) {
            throw BusinessException(SubscriptionErrorCode.SUBSCRIPTION_LIMIT_REACHED)
        }
        val (plan, category) = planOf(userId, draft)
        val subscription = subscriptions.saveAndFlush(Subscription(userId, plan))
        billing.fill(subscription)
        return subscription.toResponse(category)
    }

    @Transactional
    fun rewrite(
        userId: UUID,
        id: UUID,
        draft: SubscriptionDraft,
    ): SubscriptionResponse {
        val subscription = require(userId, id)
        val (plan, category) = planOf(userId, draft)
        subscription.rewrite(plan, clock.todayInSeoul())
        subscriptions.flush()
        billing.fill(subscription)
        return subscription.toResponse(category)
    }

    // Payments go with it (on delete cascade); transactions already recorded for them stay.
    @Transactional
    fun delete(
        userId: UUID,
        id: UUID,
    ) {
        subscriptions.delete(require(userId, id))
    }

    @Transactional(readOnly = true)
    fun summary(
        userId: UUID,
        month: YearMonth,
    ): SubscriptionSummaryResponse {
        val active = subscriptions.findAllByUserId(userId).filter { it.active }
        val committed =
            active.sumOf {
                when (it.cycle) {
                    BillingCycle.MONTHLY -> it.amount
                    BillingCycle.YEARLY -> it.amount / MONTHS_PER_YEAR
                }
            }
        val monthPayments = payments.findAllForUser(userId, month.atDay(1), month.atEndOfMonth())
        val paid = monthPayments.count { it.isPaid }
        return SubscriptionSummaryResponse(month, active.size, committed, paid, monthPayments.size - paid)
    }

    private fun planOf(
        userId: UUID,
        draft: SubscriptionDraft,
    ): Pair<SubscriptionPlan, CategoryResponse> {
        val category = categories.get(userId, draft.categoryId)
        if (category.type != CategoryType.EXPENSE) {
            throw BusinessException(SubscriptionErrorCode.SUBSCRIPTION_CATEGORY_NOT_EXPENSE)
        }
        if (draft.startDate !in START_DATES) {
            throw BusinessException(
                CommonErrorCode.INVALID_INPUT,
                violations = listOf(FieldViolation("startDate", "must be between $FIRST_START and $LAST_START")),
            )
        }
        val name =
            draft.name.filterNot { it.isISOControl() }.trim().ifEmpty {
                throw BusinessException(
                    CommonErrorCode.INVALID_INPUT,
                    violations = listOf(FieldViolation("name", "must not be blank")),
                )
            }
        val plan =
            SubscriptionPlan(
                categoryId = category.id,
                name = name,
                amount = draft.amount,
                cycle = draft.cycle,
                billingDay = draft.billingDay,
                startDate = draft.startDate,
                autoPay = draft.autoPay,
                active = draft.active,
            )
        return plan to category
    }

    private fun require(
        userId: UUID,
        id: UUID,
    ): Subscription =
        subscriptions.findByIdAndUserId(id, userId)
            ?: throw BusinessException(SubscriptionErrorCode.SUBSCRIPTION_NOT_FOUND)

    private fun Subscription.toResponse(category: CategoryResponse): SubscriptionResponse {
        val next = if (active) schedule().nextOnOrAfter(maxOf(clock.todayInSeoul(), firstBillableDate())) else null
        return SubscriptionResponse(
            id,
            name,
            amount,
            cycle,
            billingDay,
            startDate,
            autoPay,
            active,
            SubscriptionCategory.of(category),
            next,
        )
    }

    private companion object {
        const val MAX_PER_USER = 100
        const val MONTHS_PER_YEAR = 12
        val FIRST_START: LocalDate = LocalDate.of(2000, 1, 1)
        val LAST_START: LocalDate = LocalDate.of(2100, 12, 31)
        val START_DATES = FIRST_START..LAST_START
    }
}
