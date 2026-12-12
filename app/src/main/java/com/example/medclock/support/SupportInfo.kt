package com.example.medclock.support

import android.content.res.Resources
import com.example.medclock.R

data class SupportInfo(
    val information: String,
    val email: String
)

fun loadSupportInfo(resources: Resources): SupportInfo {
    return SupportInfo(
        information = resources.getString(R.string.configured_support_information).trim(),
        email = resources.getString(R.string.configured_support_email).trim()
    )
}
