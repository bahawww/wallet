package com.ivy.planned.edit

import com.ivy.data.DataObserver
import com.ivy.data.DataWriteEvent
import com.ivy.data.db.dao.read.PlannedPaymentRuleDao
import com.ivy.data.db.dao.write.WritePlannedPaymentRuleDao
import com.ivy.data.db.dao.write.WriteTransactionDao
import com.ivy.data.model.TagId
import com.ivy.data.model.Transaction
import com.ivy.data.model.primitive.AssociationId
import com.ivy.data.model.primitive.NotBlankTrimmedString
import com.ivy.data.repository.TagRepository
import com.ivy.data.repository.TransactionRepository
import com.ivy.data.repository.mapper.TagMapper
import com.ivy.legacy.datamodel.PlannedPaymentRule
import com.ivy.legacy.utils.ioThread
import com.ivy.wallet.domain.deprecated.logic.PlannedPaymentsGenerator
import java.util.UUID
import javax.inject.Inject

/** What the screen writes about a rule and its tags. */
@Suppress("LongParameterList")
class PlannedStore @Inject constructor(
    private val ruleDao: PlannedPaymentRuleDao,
    private val ruleWriter: WritePlannedPaymentRuleDao,
    private val transactionWriter: WriteTransactionDao,
    private val transactionRepository: TransactionRepository,
    private val generator: PlannedPaymentsGenerator,
    private val tagRepository: TagRepository,
    private val tagMapper: TagMapper,
    private val dataObserver: DataObserver,
) {
    /** No schedule is stored yet, the next one is the first. */
    suspend fun isFirst(): Boolean = ioThread { ruleDao.findAll().isEmpty() }

    /** A new rule with its tags and its payments. */
    suspend fun create(rule: PlannedPaymentRule, tags: Set<UUID>) {
        ioThread { ruleWriter.save(rule.toEntity()) }
        setTags(rule.id, emptySet(), tags)
        ioThread { generator.generate(rule) }
    }

    /** All but the schedule: the unpaid payments change with the rule and keep their ids. */
    suspend fun update(rule: PlannedPaymentRule) {
        ioThread {
            ruleWriter.save(rule.toEntity())
            transactionWriter.updateUnpaid(
                ruleId = rule.id,
                amount = rule.amount,
                title = rule.title,
                description = rule.description,
                accountId = rule.accountId,
                categoryId = rule.categoryId,
                type = rule.type,
            )
        }
        dataObserver.post(DataWriteEvent.TransactionsChange)
    }

    /** Another schedule or another next date: the payments are made again from the start date on. */
    suspend fun reschedule(rule: PlannedPaymentRule) {
        ioThread {
            ruleWriter.save(rule.toEntity())
            generator.generate(rule, fresh = true)
        }
    }

    /** A payment that is calculated and not saved yet, before it is paid or skipped. */
    suspend fun save(transaction: Transaction) {
        transactionRepository.save(transaction)
    }

    suspend fun setTags(ruleId: UUID, before: Set<UUID>, after: Set<UUID>) {
        val rule = AssociationId(ruleId)
        (after - before).forEach { tagRepository.associateTagToEntity(rule, TagId(it)) }
        (before - after).forEach { tagRepository.removeTagAssociation(rule, TagId(it)) }
    }

    /** Null for a blank name. */
    suspend fun createTag(name: String): UUID? {
        val valid = NotBlankTrimmedString.from(name).getOrNull() ?: return null
        val tag = with(tagMapper) { createNewTag(name = valid) }
        tagRepository.save(tag)
        return tag.id.value
    }

    /**
     * To the name of another tag: all that the old one was on goes there, and it is gone.
     * Returns the tag that has the name now.
     */
    suspend fun renameTag(id: UUID, name: String): UUID {
        val valid = NotBlankTrimmedString.from(name).getOrNull() ?: return id
        val tags = tagRepository.findAll()
        val same = tags.find { it.id.value != id && it.name.value.equals(valid.value, ignoreCase = true) }
        if (same == null) {
            tags.find { it.id.value == id }?.let { tagRepository.save(it.copy(name = valid)) }
        } else {
            val old = TagId(id)
            tagRepository.findByAllAssociatedIdForTagId(listOf(old))[old].orEmpty().forEach {
                tagRepository.associateTagToEntity(it.associatedId, same.id)
            }
            tagRepository.deleteById(old)
        }
        return same?.id?.value ?: id
    }

    suspend fun deleteTag(id: UUID) {
        tagRepository.deleteById(TagId(id))
    }
}
