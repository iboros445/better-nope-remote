package com.monuk7735.nope.remote.androidtv.protocol

import com.google.protobuf.CodedOutputStream
import java.io.ByteArrayOutputStream

/**
 * Hand-encoded `remote_ime_batch_edit` (keyboard text) message.
 *
 * The bundled generated proto classes declare RemoteEditInfo as {insert = 2, text_field_status = 3}
 * with a RemoteTextFieldStatus payload. The protocol as implemented by Android TV (and by the
 * androidtvremote2 library that Home Assistant uses) is:
 *
 *   RemoteMessage   { remote_ime_batch_edit = 21 }
 *   RemoteImeBatchEdit { int32 ime_counter = 1; int32 field_counter = 2; repeated RemoteEditInfo edit_info = 3; }
 *   RemoteEditInfo  { int32 insert = 1; RemoteImeObject text_field_status = 2; }
 *   RemoteImeObject { int32 start = 1; int32 end = 2; string value = 3; }
 *
 * so the message is built here byte-for-byte instead of through the generated builders.
 */
object ImeEncoding {
    private const val REMOTE_MESSAGE_IME_BATCH_EDIT = 21

    /**
     * Replace the focused TV text field with [text], cursor/selection at [start]..[end]
     * (defaults to the end of the text). Returns a complete RemoteMessage payload, ready for
     * [VarintFraming.sendFramedMessage].
     */
    fun batchEditMessage(
        imeCounter: Int,
        fieldCounter: Int,
        text: String,
        start: Int = text.length,
        end: Int = start,
    ): ByteArray {
        val imeObject = encode {
            it.writeInt32(1, start)
            it.writeInt32(2, end)
            it.writeString(3, text)
        }
        val editInfo = encode {
            it.writeInt32(1, 1) // insert
            it.writeByteArray(2, imeObject)
        }
        val batchEdit = encode {
            it.writeInt32(1, imeCounter)
            it.writeInt32(2, fieldCounter)
            it.writeByteArray(3, editInfo)
        }
        return encode { it.writeByteArray(REMOTE_MESSAGE_IME_BATCH_EDIT, batchEdit) }
    }

    private fun encode(block: (CodedOutputStream) -> Unit): ByteArray {
        val bos = ByteArrayOutputStream()
        val out = CodedOutputStream.newInstance(bos)
        block(out)
        out.flush()
        return bos.toByteArray()
    }
}
