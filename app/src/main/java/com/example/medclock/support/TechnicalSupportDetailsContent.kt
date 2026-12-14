package com.example.medclock.support

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.example.medclock.R
import com.example.medclock.ui.theme.MedClockIcon
import com.example.medclock.ui.theme.MedSymbol

/**
 * Stateful composable displaying configured technical support information and FAQ questions.
 *
 * @param modifier Layout modifier.
 */
@Composable
fun ConfiguredTechnicalSupportDetails(modifier: Modifier = Modifier) {
    TechnicalSupportDetailsContent(
        supportInfo = loadSupportInfo(LocalContext.current.resources),
        modifier = modifier
    )
}

/**
 * Technical support details layout rendering support contact info, email action, and expandable FAQ cards.
 *
 * @param supportInfo Loaded [SupportInfo] details.
 * @param modifier Layout modifier.
 */
@Composable
fun TechnicalSupportDetailsContent(
    supportInfo: SupportInfo,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var informationExpanded by rememberSaveable { mutableStateOf(false) }
    val stateLabel = stringResource(
        if (informationExpanded) R.string.support_expanded else R.string.support_collapsed
    )
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedCard(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
            Row(
                modifier = Modifier.fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .testTag("supportInformationToggle")
                    .semantics { stateDescription = stateLabel }
                    .clickable(role = Role.Button) { informationExpanded = !informationExpanded }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.support_information_label),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                MedClockIcon(
                    symbol = MedSymbol.Chevron,
                    modifier = Modifier.size(24.dp).rotate(if (informationExpanded) -90f else 90f),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (informationExpanded) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = supportInfo.information.ifBlank {
                            stringResource(R.string.support_information_unavailable)
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag("supportInformationValue")
                    )
                    SupportQuestions()
                }
            }
        }
        OutlinedCard(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.support_email_label),
                    style = MaterialTheme.typography.titleMedium
                )
                SelectionContainer {
                    Text(
                        text = supportInfo.email.ifBlank {
                            stringResource(R.string.support_email_unavailable)
                        },
                        modifier = Modifier.testTag("supportEmailValue")
                    )
                }
                if (supportInfo.email.isNotBlank()) {
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(
                                Intent.ACTION_SENDTO,
                                Uri.fromParts("mailto", supportInfo.email, null)
                            )
                            try {
                                context.startActivity(intent)
                            } catch (_: ActivityNotFoundException) {
                                Toast.makeText(context, R.string.support_no_email_app, Toast.LENGTH_LONG).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .testTag("supportContactButton")
                    ) {
                        Text(stringResource(R.string.support_contact_action))
                    }
                }
            }
        }
    }
}

private val supportQuestions = listOf(
    R.string.support_question_1 to R.string.support_answer_1,
    R.string.support_question_2 to R.string.support_answer_2,
    R.string.support_question_3 to R.string.support_answer_3,
    R.string.support_question_4 to R.string.support_answer_4,
    R.string.support_question_5 to R.string.support_answer_5,
    R.string.support_question_6 to R.string.support_answer_6
)

/** Expandable FAQ list rendering questions and step-by-step answers. */
@Composable
private fun SupportQuestions() {
    var expandedIndex by rememberSaveable { mutableStateOf(-1) }
    Column(modifier = Modifier.fillMaxWidth().testTag("supportQuestions")) {
        supportQuestions.forEachIndexed { index, (question, answer) ->
            val expanded = expandedIndex == index
            val stateLabel = stringResource(if (expanded) R.string.support_expanded else R.string.support_collapsed)
            Row(
                modifier = Modifier.fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("supportQuestion$index")
                    .semantics { stateDescription = stateLabel }
                    .clickable(role = Role.Button) {
                        expandedIndex = if (expanded) -1 else index
                    }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(question),
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                MedClockIcon(
                    symbol = MedSymbol.Chevron,
                    modifier = Modifier.size(24.dp).rotate(if (expanded) -90f else 90f),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (expanded) {
                val steps = stringResource(answer).lines().filter { it.isNotBlank() }
                Column(
                    modifier = Modifier.fillMaxWidth().padding(start = 2.dp, end = 4.dp, bottom = 12.dp)
                        .testTag("supportAnswer$index"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    steps.forEachIndexed { stepIndex, step ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text(
                                text = "${stepIndex + 1}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = step,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                                    .testTag("supportAnswer${index}Step$stepIndex")
                            )
                        }
                    }
                }
            }
            if (index < supportQuestions.lastIndex) HorizontalDivider()
        }
    }
}
