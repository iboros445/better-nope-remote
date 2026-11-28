package com.monuk7735.nope.remote.androidtv

import com.google.protobuf.CodedInputStream
import com.google.protobuf.WireFormat
import com.monuk7735.nope.remote.androidtv.protocol.ImeEncoding
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Checks the keyboard-text message against the field layout Android TV expects
 * (as used by androidtvremote2 / Home Assistant):
 * RemoteMessage{21: RemoteImeBatchEdit{1: ime_counter, 2: field_counter,
 *   3: RemoteEditInfo{1: insert, 2: RemoteImeObject{1: start, 2: end, 3: value}}}}
 */
class ImeEncodingTest {

    /** Decodes one message level into fieldNumber -> list of raw values (Int, or ByteArray for length-delimited). */
    private fun fields(bytes: ByteArray): Map<Int, List<Any>> {
        val input = CodedInputStream.newInstance(bytes)
        val result = linkedMapOf<Int, MutableList<Any>>()
        while (!input.isAtEnd) {
            val tag = input.readTag()
            val field = WireFormat.getTagFieldNumber(tag)
            val value: Any = when (WireFormat.getTagWireType(tag)) {
                WireFormat.WIRETYPE_VARINT -> input.readInt32()
                WireFormat.WIRETYPE_LENGTH_DELIMITED -> input.readByteArray()
                else -> error("unexpected wire type in field $field")
            }
            result.getOrPut(field) { mutableListOf() }.add(value)
        }
        return result
    }

    private fun Map<Int, List<Any>>.bytes(field: Int) = this.getValue(field).single() as ByteArray
    private fun Map<Int, List<Any>>.int(field: Int) = this.getValue(field).single() as Int

    @Test
    fun batchEditUsesTheTvFieldLayout() {
        val msg = fields(ImeEncoding.batchEditMessage(imeCounter = 7, fieldCounter = 3, text = "cats"))
        assertEquals(setOf(21), msg.keys)

        val batch = fields(msg.bytes(21))
        assertEquals(7, batch.int(1))
        assertEquals(3, batch.int(2))

        val edit = fields(batch.bytes(3))
        assertEquals(1, edit.int(1)) // insert
        assertEquals(setOf(1, 2), edit.keys)

        val ime = fields(edit.bytes(2))
        assertEquals(4, ime.int(1)) // start = end of text
        assertEquals(4, ime.int(2)) // end
        assertEquals("cats", String(ime.bytes(3), Charsets.UTF_8))
    }

    @Test
    fun batchEditKeepsUnicodeAndCustomCursor() {
        val text = "שלום tv"
        val msg = fields(ImeEncoding.batchEditMessage(1, 2, text, start = 2, end = 4))
        val ime = fields(fields(fields(msg.bytes(21)).bytes(3)).bytes(2))
        assertEquals(2, ime.int(1))
        assertEquals(4, ime.int(2))
        assertEquals(text, String(ime.bytes(3), Charsets.UTF_8))
    }

    @Test
    fun emptyTextClearsTheField() {
        val msg = fields(ImeEncoding.batchEditMessage(1, 1, ""))
        val ime = fields(fields(fields(msg.bytes(21)).bytes(3)).bytes(2))
        // Written explicitly (decodes the same as omitted proto3 defaults): empty value, cursor 0.
        assertEquals(0, ime.int(1))
        assertEquals(0, ime.int(2))
        assertEquals("", String(ime.bytes(3), Charsets.UTF_8))
    }
}
