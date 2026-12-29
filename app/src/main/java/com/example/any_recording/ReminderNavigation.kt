package com.example.any_recording

/** Pure parser for notification navigation payloads. */
fun parseOpenRecordId(action: String?, recordId: Long): Long? =
    recordId.takeIf { action == MainActivity.ACTION_OPEN_RECORD && it != 0L }
