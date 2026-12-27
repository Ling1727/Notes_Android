package com.ling.notes_android.ui.login

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ling.notes_android.ui.components.MojiBrandLockup
import com.ling.notes_android.ui.components.MojiIconButton
import com.ling.notes_android.ui.components.MojiPrimaryButton
import com.ling.notes_android.ui.components.MojiTextField
import com.ling.notes_android.ui.components.MojiTextButton
import com.ling.notes_android.ui.icons.AppIcons
import com.ling.notes_android.ui.theme.MojiTheme

private const val DEMO_USERNAME = "ling"
private const val DEMO_PASSWORD = "123456"

/**
 * Full-screen DSH-style login: brand lockup, hairline-bordered form card, inline error banner,
 * demo-account shortcut and a loading primary button. The form is scrollable and IME-aware so
 * the password field and submit button stay reachable when the keyboard is open.
 *
 * Pure UI: all auth decisions (empty fields, wrong credentials, loading) come from the caller via
 * [isLoggingIn], [errorMessage] and [onLogin].
 */
@Composable
fun LoginScreen(
    isLoggingIn: Boolean,
    errorMessage: String?,
    onLogin: (username: String, password: String) -> Unit,
    onClearError: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MojiTheme.colors
    val typography = MojiTheme.typography
    val focusManager = LocalFocusManager.current

    var username by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    val passwordFocusRequester = remember { FocusRequester() }

    fun submit() {
        if (isLoggingIn) return
        focusManager.clearFocus()
        onLogin(username, password)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .imePadding()
            .testTag("login_screen"),
    ) {
        // Restrained primary glow behind the brand area (low alpha, no hard edges).
        Canvas(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(340.dp),
        ) {
            val center = Offset(size.width * 0.84f, size.height * 0.22f)
            val radius = size.width * 0.62f
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colors.primary.copy(alpha = if (colors.isDark) 0.18f else 0.10f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 460.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
        ) {
            Spacer(Modifier.height(40.dp))

            MojiBrandLockup(markSize = 46.dp)

            Spacer(Modifier.height(40.dp))

            Text(
                text = "登录到墨记",
                style = typography.screenTitle.copy(fontSize = 26.sp, lineHeight = 34.sp),
                color = colors.textPrimary,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "本地优先的 Markdown 笔记，把灵感安静地留在这里。",
                style = typography.bodySmall,
                color = colors.textSecondary,
            )

            Spacer(Modifier.height(24.dp))

            // ---- Form card ------------------------------------------------------------------
            Surface(
                modifier = Modifier.fillMaxWidth().testTag("login_form"),
                shape = RoundedCornerShape(18.dp),
                color = colors.surface,
                contentColor = colors.textPrimary,
                border = BorderStroke(1.dp, colors.border),
                tonalElevation = 0.dp,
                shadowElevation = 1.dp,
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(18.dp)) {
                    FieldLabel(text = "账号")
                    Spacer(Modifier.height(7.dp))
                    MojiTextField(
                        value = username,
                        onValueChange = {
                            username = it
                            onClearError()
                        },
                        placeholder = "请输入账号",
                        leadingIcon = AppIcons.Person,
                        enabled = !isLoggingIn,
                        isError = errorMessage != null,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Next,
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { passwordFocusRequester.requestFocus() },
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("login_username"),
                    )

                    Spacer(Modifier.height(14.dp))

                    FieldLabel(text = "密码")
                    Spacer(Modifier.height(7.dp))
                    MojiTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            onClearError()
                        },
                        placeholder = "请输入密码",
                        leadingIcon = AppIcons.Lock,
                        trailingIcon = {
                            MojiIconButton(
                                icon = if (passwordVisible) AppIcons.EyeOff else AppIcons.Eye,
                                contentDescription = if (passwordVisible) "隐藏密码" else "显示密码",
                                onClick = { passwordVisible = !passwordVisible },
                                tint = colors.textSecondary,
                                containerColor = Color.Transparent,
                                borderColor = null,
                                shape = CircleShape,
                                size = 38.dp,
                                iconSize = 20.dp,
                                enabled = !isLoggingIn,
                                testTag = "login_toggle_password",
                            )
                        },
                        enabled = !isLoggingIn,
                        isError = errorMessage != null,
                        visualTransformation = if (passwordVisible) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(passwordFocusRequester)
                            .testTag("login_password"),
                    )

                    // Inline error banner: appears between the fields and the submit button so
                    // it is read as part of the form instead of floating somewhere else.
                    AnimatedVisibility(
                        visible = errorMessage != null,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(colors.danger.copy(alpha = 0.08f))
                                .border(1.dp, colors.danger.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("login_error")
                                .semantics { liveRegion = LiveRegionMode.Polite },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = AppIcons.Warning,
                                contentDescription = null,
                                tint = colors.danger,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = errorMessage.orEmpty(),
                                style = typography.caption.copy(fontSize = 13.sp, lineHeight = 19.sp),
                                color = colors.danger,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    Spacer(Modifier.height(18.dp))

                    MojiPrimaryButton(
                        text = "登录",
                        onClick = { submit() },
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !isLoggingIn,
                        loading = isLoggingIn,
                        loadingText = "正在登录…",
                        testTag = "login_submit",
                        height = 52.dp,
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // ---- Demo account hint ----------------------------------------------------------
            Surface(
                modifier = Modifier.fillMaxWidth().testTag("login_demo_hint"),
                shape = RoundedCornerShape(14.dp),
                color = colors.surface,
                contentColor = colors.textPrimary,
                border = BorderStroke(1.dp, colors.border),
                tonalElevation = 0.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.primarySoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = AppIcons.Sparkle,
                            contentDescription = null,
                            tint = colors.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "演示账号",
                            style = typography.label,
                            color = colors.textPrimary,
                        )
                        Spacer(Modifier.height(2.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = DEMO_USERNAME,
                                style = typography.mono.copy(fontWeight = FontWeight.Medium),
                                color = colors.textPrimary,
                            )
                            Text(
                                text = " / ",
                                style = typography.mono,
                                color = colors.textTertiary,
                            )
                            Text(
                                text = DEMO_PASSWORD,
                                style = typography.mono.copy(fontWeight = FontWeight.Medium),
                                color = colors.textPrimary,
                            )
                        }
                    }
                    MojiTextButton(
                        text = "填入",
                        onClick = {
                            username = DEMO_USERNAME
                            password = DEMO_PASSWORD
                            onClearError()
                        },
                        enabled = !isLoggingIn,
                        testTag = "fill_demo_account",
                        contentDescription = "填入演示账号",
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = AppIcons.Shield,
                    contentDescription = null,
                    tint = colors.success,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = "数据仅保存在此设备 · 本地优先",
                    style = typography.caption,
                    color = colors.textTertiary,
                )
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "MOJI NOTES · v1.0",
                style = typography.caption.copy(
                    fontSize = 10.sp,
                    lineHeight = 16.sp,
                    letterSpacing = 1.6.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = colors.textTertiary,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun FieldLabel(text: String) {
    Text(
        text = text,
        style = MojiTheme.typography.label,
        color = MojiTheme.colors.textSecondary,
    )
}
