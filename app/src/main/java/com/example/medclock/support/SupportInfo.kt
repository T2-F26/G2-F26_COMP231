package com.example.medclock.support

import android.content.res.Resources
import com.example.medclock.R

/**
 * Technical support contact details and application build information model.
 *
 * @property information Support documentation or help text.
 * @property email Support email contact address.
 */
data class SupportInfo(
    val information: String,
    val email: String
)

/**
 * Loads configured support contact details from application string resources.
 *
 * @param resources Application resources.
 * @return Loaded [SupportInfo] instance.
 */
fun loadSupportInfo(resources: Resources): SupportInfo {
    return SupportInfo(
        information = resources.getString(R.string.configured_support_information).trim(),
        email = resources.getString(R.string.configured_support_email).trim()
    )
}
