package com.eventsphere.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.eventsphere.app.ui.theme.AppColors
import com.eventsphere.app.ui.theme.IndigoPrimary
import com.eventsphere.app.ui.theme.LightAppColors

/**
 * A labeled text field matching the rounded, bordered inputs seen in the
 * Login / Registration screenshots. Used across the Student module.
 *
 * [imeAction] defaults to Next so a multi-field form advances with the keyboard;
 * pass ImeAction.Done plus [onImeAction] on the last field to submit from there.
 *
 * [colors] defaults to the fixed light palette the login/register screens use; forms
 * inside a portal pass LocalAppColors.current so they follow the Light/Dark theme.
 */
@Composable
fun LabeledTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    isPassword: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    onImeAction: () -> Unit = {},
    supportingText: String? = null,
    errorText: String? = null,
    colors: AppColors = LightAppColors,
    singleLine: Boolean = true,
    minLines: Int = 1,
    capitalization: KeyboardCapitalization? = null
) {
    var passwordVisible by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = colors.textPrimary,
            modifier = Modifier.padding(bottom = 6.dp)
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder) },
            leadingIcon = leadingIcon?.let { icon -> { Icon(icon, contentDescription = null) } },
            trailingIcon = if (isPassword) {
                {
                    val icon = if (passwordVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff
                    IconButton(onClick = { passwordVisible = !passwordVisible }) {
                        Icon(
                            icon,
                            // Describes what the button does now, which is what a
                            // screen reader user needs to hear.
                            contentDescription = if (passwordVisible) "Hide password" else "Show password"
                        )
                    }
                }
            } else null,
            visualTransformation = if (isPassword && !passwordVisible) {
                PasswordVisualTransformation()
            } else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(
                keyboardType = if (isPassword) KeyboardType.Password else keyboardType,
                // Auto-capitalising an email or ID field just makes it wrong.
                capitalization = capitalization ?: when {
                    isPassword || keyboardType == KeyboardType.Email -> KeyboardCapitalization.None
                    else -> KeyboardCapitalization.Words
                },
                autoCorrectEnabled = false,
                imeAction = imeAction
            ),
            keyboardActions = KeyboardActions(
                onNext = { focusManager.moveFocus(FocusDirection.Down) },
                onDone = {
                    focusManager.clearFocus()
                    onImeAction()
                }
            ),
            singleLine = singleLine,
            minLines = minLines,
            isError = errorText != null,
            shape = RoundedCornerShape(12.dp),
            // Text, cursor and icon colors come from [colors], not the Material theme: the
            // login/register screens are always light, and in dark mode the theme's
            // white text was invisible on them.
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = colors.textPrimary,
                unfocusedTextColor = colors.textPrimary,
                errorTextColor = colors.textPrimary,
                disabledTextColor = colors.textMuted,
                focusedPlaceholderColor = colors.textMuted,
                unfocusedPlaceholderColor = colors.textMuted,
                errorPlaceholderColor = colors.textMuted,
                focusedLeadingIconColor = IndigoPrimary,
                unfocusedLeadingIconColor = colors.textSecondary,
                errorLeadingIconColor = colors.error,
                focusedTrailingIconColor = colors.textSecondary,
                unfocusedTrailingIconColor = colors.textSecondary,
                errorTrailingIconColor = colors.error,
                cursorColor = IndigoPrimary,
                errorCursorColor = colors.error,
                focusedBorderColor = IndigoPrimary,
                unfocusedBorderColor = colors.border,
                errorBorderColor = colors.error
            ),
            modifier = Modifier.fillMaxWidth()
        )
        val helper = errorText ?: supportingText
        if (helper != null) {
            Text(
                text = helper,
                color = if (errorText != null) colors.error else colors.textMuted,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
            )
        }
    }
}

/** Primary filled call-to-action button (e.g. "Log in", "Create account"). */
@Composable
fun PrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false
) {
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = IndigoPrimary,
            contentColor = Color.White,
            disabledContainerColor = IndigoPrimary.copy(alpha = 0.35f),
            disabledContentColor = Color.White.copy(alpha = 0.7f)
        ),
        modifier = modifier
            .fillMaxWidth()
            // A 48dp minimum keeps the main call to action a comfortable tap target.
            .defaultMinSize(minHeight = 48.dp)
            .padding(vertical = 4.dp)
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = Color.White,
                strokeWidth = 2.dp
            )
        } else {
            Text(text, style = MaterialTheme.typography.titleMedium)
        }
    }
}
