package app.tetherfree

import org.junit.Assert.*
import org.junit.Test

class ManagedApnTest {
    private val source = ApnRow(1, "original", "default,supl,rcs", 0)
    private val target = ApnRow(2, "created", SKT_TYPES, 4)
    private val skt = mapOf("apn" to SKT_5G, "numeric" to "45005", "carrier_enabled" to "1",
        "mcc" to "450", "mnc" to "05", "protocol" to "IPV4V6", "roaming_protocol" to "IP")
    private val journal = object : ManagedJournal { override var record: ManagedRecord? = null }
    private val rows = object : ManagedRows {
        var active = 10
        var preferred = 1L
        var item: ApnRow? = null
        var inserted = 0
        var rejected = false
        var switchDuringApply = false
        var failAfterSelect = false
        var originalOk = true
        var stored: ApnRow? = null
        var storedValues = skt
        var simValues = skt
        var sharedWithKt = false
        override fun sourceFor(sub: Int, selected: ApnRow): ApnRow {
            assertEquals(10, sub)
            return sktSource(selected, selected, stored ?: selected, simValues::get, storedValues::get)
        }
        override fun checkOwner(record: ManagedRecord, applying: Boolean) {
            check(!sharedWithKt && (stored == null || stored == record.original))
            check(originalOk && record.original.id == 1L && (!applying || active == record.sub))
        }
        override fun preferredId(sub: Int) = preferred
        override fun setPreferred(sub: Int, id: Long?) {
            assertEquals(target, journal.record?.created)
            preferred = checkNotNull(id)
            if (failAfterSelect && id == target.id) error("transport closed")
        }
        override fun insertSeparate(record: ManagedRecord): Long {
            assertEquals(record, journal.record)
            check(!rejected)
            inserted++
            item = target
            if (switchDuringApply) active = 11
            return target.id
        }
        override fun findSeparate(record: ManagedRecord) = item
        override fun removeSeparate(record: ManagedRecord, expected: ApnRow) {
            assertEquals(1L, preferred)
            assertEquals(item, expected)
            item = null
        }
    }
    private val managed = ManagedApn(rows, journal)
    private fun apply(row: ApnRow = source) = managed.apply(10, 23, row)

    @Test fun foldProfileIsScopedAndWorksAfterEarlierPatch() {
        assertTrue(useSeparateApn(true, 37, "45005", SKT_5G))
        assertFalse(useSeparateApn(false, 37, "45005", SKT_5G))
        assertFalse(useSeparateApn(true, 35, "45005", SKT_5G))
        assertFalse(useSeparateApn(true, 37, "45008", SKT_5G))
        assertFalse(useSeparateApn(true, 37, "45005", "tethering.sktelecom.com"))
        val patched = source.copy(type = SKT_TYPES, edited = 4)
        assertEquals(target, apply(patched))
        assertEquals(patched, journal.record?.original)
        assertEquals(target, apply(target))
        assertEquals(1, rows.inserted)
        ManagedApn(rows, journal).restore()
        assertRestored()
    }

    @Test fun fold8UsesStoredOriginalEvenIfSimListOmitsDunOrHasDifferentMetadata() {
        rows.stored = source.copy(identity = "storage", type = SKT_TYPES, edited = 4)
        rows.simValues = skt + ("sub_id" to "10")
        rows.storedValues = skt + ("sub_id" to "-1")
        assertNotEquals(source, rows.stored) // 1.6.0 rejected this pair at checkOwner.
        assertEquals(target, apply())
        assertEquals(rows.stored, journal.record?.original)
        assertEquals(2L, rows.preferred)
        assertEquals(target, apply(target))
        assertEquals(1, rows.inserted)
        ManagedApn(rows, journal).restore()
        assertRestored()
    }

    @Test fun missingOrChangedRecordsAreNotReconciled() {
        for ((sim, stored) in listOf(null to source, source to null, source.copy(identity = "changed") to source,
                source to source.copy(id = 2), source to source.copy(type = "default,supl,rcs,mms"))) {
            assertThrows(ApnPrecondition::class.java) { sktSource(source, sim, stored, skt::get, skt::get) }
        }
    }

    @Test fun realProfileMismatchOrSharedSimStopsBeforeInsert() {
        for (change in listOf("numeric" to "45008", "mnc" to "08", "apn" to "internet",
                "carrier_enabled" to "0", "protocol" to "IP", "roaming_protocol" to "IPV6",
                "proxy" to "custom", "user" to "custom", "mvno_type" to "spn")) {
            rows.storedValues = skt + change
            assertThrows(ApnPrecondition::class.java) { apply() }
            rows.storedValues = skt
            rows.simValues = skt + change
            assertThrows(ApnPrecondition::class.java) { apply() }
            rows.simValues = skt
        }
        rows.sharedWithKt = true
        assertThrows(IllegalStateException::class.java) { apply() }
        assertEquals(0, rows.inserted)
        assertRestored()
    }

    @Test fun doNotDropOtherFunctionsOrGuessCarrier() {
        for (type in listOf(null, "*", "default,supl,rcs,mms", "default,ims", "default,supl,rcs,rcs")) {
            assertThrows(IllegalStateException::class.java) { apply(source.copy(type = type)) }
        }
        assertThrows(IllegalStateException::class.java) { managed.apply(10, -1, source) }
        assertEquals(0, rows.inserted)
    }

    @Test fun rejectedInsertLeavesOriginal() {
        rows.rejected = true
        assertThrows(IllegalStateException::class.java) { apply() }
        assertRestored()
    }

    @Test fun simSwitchBeforeSelectionRollsBack() {
        rows.switchDuringApply = true
        assertThrows(IllegalStateException::class.java) { apply() }
        assertRestored()
    }

    @Test fun failureAfterCommittedSelectionRollsBack() {
        rows.failAfterSelect = true
        assertThrows(IllegalStateException::class.java) { apply() }
        assertRestored()
    }

    @Test fun conflictingChangesNeverCauseDeletionOrReselection() {
        apply()
        rows.item = target.copy(identity = "external")
        assertThrows(IllegalStateException::class.java) { managed.restore() }
        assertEquals(2L, rows.preferred)
        rows.item = target
        rows.preferred = 9
        assertThrows(IllegalStateException::class.java) { managed.restore() }
        assertEquals(9L, rows.preferred)
        rows.preferred = 1
        rows.originalOk = false
        assertThrows(IllegalStateException::class.java) { managed.restore() }
        assertNotNull(journal.record)
        assertNotNull(rows.item)
        rows.originalOk = true
        managed.restore()
        assertRestored()
    }

    @Test fun incompleteOwnershipRecordDoesNotAuthorizeDeletion() {
        apply()
        journal.record = journal.record!!.copy(created = null)
        assertThrows(IllegalStateException::class.java) { managed.restore() }
        assertEquals(target, rows.item)
    }

    private fun assertRestored() {
        assertNull(journal.record)
        assertNull(rows.item)
        assertEquals(1L, rows.preferred)
    }
}
