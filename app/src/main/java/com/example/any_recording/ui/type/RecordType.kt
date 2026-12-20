package com.example.any_recording.ui.type

import androidx.annotation.StringRes
import com.example.any_recording.R
import com.example.any_recording.data.RecordType

@get:StringRes
val RecordType.labelResId: Int
    get() = when (this) {
        RecordType.ACCOUNT_PASSWORD -> R.string.type_account_password
        RecordType.BANK_CARD -> R.string.type_bank_card
        RecordType.PHONE_CARD -> R.string.type_phone_card
        RecordType.SUBSCRIPTION -> R.string.type_subscription
        RecordType.SERVER -> R.string.type_server
        RecordType.NOTE -> R.string.type_note
    }
