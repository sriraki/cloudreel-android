package com.cloudreel.mobile.ui.auth

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ColumnScope
import com.cloudreel.mobile.ui.components.TwoPane
import com.cloudreel.mobile.ui.components.sideInsets
import com.cloudreel.mobile.ui.components.isPhoneSideways
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.cloudreel.mobile.R
import com.cloudreel.mobile.theme.CRMagenta
import com.cloudreel.mobile.theme.ErrorRed
import com.cloudreel.mobile.ui.components.BottomActionBar
import com.cloudreel.mobile.ui.components.contentWidth
import com.cloudreel.mobile.ui.components.CloudReelTopBar
import com.cloudreel.mobile.ui.components.CloudReelInputField
import com.cloudreel.mobile.ui.components.GradientButton

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SignUpScreen(
    viewModel: AuthViewModel,
    onNavigateToHome: () -> Unit,
    onNavigateToLogin: () -> Unit
) {
    val state by viewModel.signUpState.collectAsState()
    val focusManager = LocalFocusManager.current

    LaunchedEffect(Unit) {
        viewModel.navEvents.collect { event ->
            if (event is AuthNavigationEvent.NavigateToHome) {
                onNavigateToHome()
            }
        }
    }

    val errorBanner: @Composable () -> Unit = {
        if (!state.generalError.isNullOrBlank()) {
            Text(
                text = state.generalError.orEmpty(),
                color = ErrorRed,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(bottom = 16.dp)
            )
        }
    }
    val nameField: @Composable () -> Unit = {
        // Full Name
        CloudReelInputField(
            value = state.fullName,
            onValueChange = viewModel::onSignUpFullNameChanged,
            label = stringResource(R.string.fullname_label),
            placeholder = stringResource(R.string.fullname_placeholder),
            leadingIcon = Icons.Default.Person,
            errorMessage = state.fullNameError,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Text,
                imeAction = ImeAction.Next
            ),
            keyboardActions = KeyboardActions(
                onNext = { focusManager.moveFocus(FocusDirection.Next) }
            )
        )
    }
    val emailField: @Composable () -> Unit = {
        // Work Email
        CloudReelInputField(
            value = state.email,
            onValueChange = viewModel::onSignUpEmailChanged,
            label = stringResource(R.string.email_label),
            placeholder = stringResource(R.string.email_placeholder),
            leadingIcon = Icons.Default.Mail,
            errorMessage = state.emailError,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Email,
                imeAction = ImeAction.Next
            ),
            keyboardActions = KeyboardActions(
                onNext = { focusManager.moveFocus(FocusDirection.Next) }
            )
        )
    }
    val passwordField: @Composable () -> Unit = {
        // Password
        CloudReelInputField(
            value = state.password,
            onValueChange = viewModel::onSignUpPasswordChanged,
            label = stringResource(R.string.password_label),
            placeholder = stringResource(R.string.password_placeholder),
            leadingIcon = Icons.Default.Lock,
            isPassword = true,
            isPasswordVisible = state.isPasswordVisible,
            onTogglePasswordVisibility = viewModel::toggleSignUpPasswordVisibility,
            errorMessage = state.passwordError,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Next
            ),
            keyboardActions = KeyboardActions(
                onNext = { focusManager.moveFocus(FocusDirection.Next) }
            )
        )
    }
    val confirmField: @Composable () -> Unit = {
        // Confirm Password
        CloudReelInputField(
            value = state.confirmPassword,
            onValueChange = viewModel::onSignUpConfirmPasswordChanged,
            label = stringResource(R.string.confirm_password_label),
            placeholder = stringResource(R.string.confirm_password_placeholder),
            leadingIcon = Icons.Default.Lock,
            isPassword = true,
            isPasswordVisible = state.isPasswordVisible,
            onTogglePasswordVisibility = viewModel::toggleSignUpPasswordVisibility,
            errorMessage = state.confirmPasswordError,
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Password,
                imeAction = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    focusManager.clearFocus()
                    viewModel.signUp()
                }
            )
        )
    }
    val signInLink: @Composable () -> Unit = {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = stringResource(R.string.already_have_account),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterVertically)
            )
            Spacer(modifier = Modifier.padding(horizontal = 4.dp))
            Text(
                text = stringResource(R.string.sign_in_link),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = CRMagenta,
                modifier = Modifier
                    .clickable { onNavigateToLogin() }
                    .padding(4.dp)
            )
        }
    }
    val createButton: @Composable ColumnScope.() -> Unit = {
        GradientButton(
            text = stringResource(R.string.create_account),
            onClick = {
                focusManager.clearFocus()
                viewModel.signUp()
            },
            isLoading = state.isLoading,
            showTrailingArrow = true
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier.fillMaxSize().sideInsets()
        ) {
            CloudReelTopBar(
                title = stringResource(R.string.create_account),
                onBackClick = onNavigateToLogin
            )

            if (isPhoneSideways()) {
                TwoPane(
                    startWeight = 1.7f,
                    start = {
                        errorBanner()
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Column(Modifier.weight(1f)) { nameField() }
                            Column(Modifier.weight(1f)) { emailField() }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            Column(Modifier.weight(1f)) { passwordField() }
                            Column(Modifier.weight(1f)) { confirmField() }
                        }
                    },
                    end = {
                        createButton()
                        Spacer(modifier = Modifier.height(12.dp))
                        signInLink()
                    }
                )
            } else {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .contentWidth()
                        .padding(horizontal = 16.dp),
                    horizontalAlignment = Alignment.Start
                ) {
                    Text(
                        text = stringResource(R.string.signup_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    errorBanner()

                    nameField()

                    Spacer(modifier = Modifier.height(18.dp))

                    emailField()

                    Spacer(modifier = Modifier.height(18.dp))

                    passwordField()

                    Spacer(modifier = Modifier.height(18.dp))

                    confirmField()

                    Spacer(modifier = Modifier.height(24.dp))

                    signInLink()

                    Spacer(modifier = Modifier.height(16.dp))
                }

                BottomActionBar(createButton)
            }
        }
    }
}
