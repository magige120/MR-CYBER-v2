package com.privateagent.private_agent.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.privateagent.private_agent.R
import com.privateagent.private_agent.firebase.attemptAutoSignIn
import com.privateagent.private_agent.firebase.onGoogleSignInClicked
import com.privateagent.private_agent.ui.components.CyberBrandWordmark
import com.privateagent.private_agent.ui.components.CyberFrameCard
import com.privateagent.private_agent.ui.components.CyberPrimaryButton
import com.privateagent.private_agent.ui.theme.JarvisColors

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(JarvisColors.PureBlack)
    ) {
        // Dramatic hooded sentinel + glowing blue holographic globe + concentric portal floor rings
        Image(
            painter = painterResource(R.drawable.img_cyber_auth_bg_1798571934909),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            modifier = Modifier.fillMaxSize()
        )

        // Balanced vignette keeping the sentinel & floor portal visible while ensuring text legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to Color(0x4001050D),
                        0.34f to Color(0x1401050D),
                        0.58f to Color(0x9901050D),
                        0.88f to Color(0x7A01050D),
                        1.0f to Color(0x2801050D)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.weight(1f, fill = true))
            Spacer(Modifier.height(140.dp))

            // Brand wordmark with curved glowing blue energy swooshes
            CyberBrandWordmark(
                primaryText = "JARVIS",
                versionText = "V1",
                fontSize = 31.sp,
                showArcs = true
            )

            Spacer(Modifier.height(42.dp))

            // Chamfered glowing cyber card with overlapping circular avatar medallion
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.TopCenter
            ) {
                CyberFrameCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 34.dp),
                    padding = PaddingValues(start = 22.dp, end = 22.dp, top = 46.dp, bottom = 22.dp)
                ) {
                    Text(
                        text = "Welcome Back",
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = Color.White,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = JarvisColors.Slate300)) {
                                append("Sign in to continue with ")
                            }
                            withStyle(SpanStyle(color = JarvisColors.ArcCyan, fontWeight = FontWeight.Bold)) {
                                append("JARVIS V1")
                            }
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(20.dp))

                    CyberInfoFieldPill(
                        icon = Icons.Rounded.AutoAwesome,
                        label = "Neural Swahili & Camera Vision"
                    )
                    Spacer(Modifier.height(10.dp))
                    CyberInfoFieldPill(
                        icon = Icons.Rounded.Lock,
                        label = "Protected by Google Sign-In"
                    )

                    if (!errorMessage.isNullOrBlank()) {
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = JarvisColors.Danger,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(Modifier.height(20.dp))

                    // Signature glowing ice-white-to-sky-blue Log In button
                    CyberPrimaryButton(
                        text = "Log In with Google",
                        isLoading = isLoading,
                        enabled = !isLoading,
                        modifier = Modifier.testTag("google_sign_in_button"),
                        onClick = {
                            errorMessage = null
                            isLoading = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                },
                                scope = scope,
                                onAuthCancelled = {
                                    isLoading = false
                                    errorMessage = "Sign-in was cancelled. Please select a Google account to continue."
                                }
                            )
                        }
                    )

                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            color = JarvisColors.ArcCyan.copy(alpha = 0.28f)
                        )
                        Text(
                            text = "  secure  ",
                            style = MaterialTheme.typography.bodySmall,
                            color = JarvisColors.Slate300
                        )
                        HorizontalDivider(
                            modifier = Modifier.weight(1f),
                            color = JarvisColors.ArcCyan.copy(alpha = 0.28f)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = JarvisColors.ArcCyan,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Firebase Cloud Sync • Gemini AI",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = JarvisColors.ArcCyan
                        )
                    }
                }

                // Overlapping glowing circular user medallion breaking out of top panel edge
                Box(
                    modifier = Modifier
                        .offset(y = (-2).dp)
                        .size(72.dp)
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    listOf(
                                        JarvisColors.ArcCyan.copy(alpha = 0.72f),
                                        JarvisColors.CyberBlue.copy(alpha = 0.28f),
                                        Color.Transparent
                                    )
                                ),
                                radius = size.minDimension * 0.78f
                            )
                        }
                        .clip(CircleShape)
                        .background(Color(0xFF041428))
                        .border(
                            BorderStroke(
                                2.4.dp,
                                Brush.verticalGradient(
                                    listOf(JarvisColors.CyberIce, JarvisColors.ArcCyan, JarvisColors.CyberBlue)
                                )
                            ),
                            CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = "Account",
                        tint = JarvisColors.Slate50,
                        modifier = Modifier.size(38.dp)
                    )
                }
            }

            Spacer(Modifier.height(34.dp))
        }
    }
}

@Composable
private fun CyberInfoFieldPill(
    icon: ImageVector,
    label: String
) {
    val shape = RoundedCornerShape(24.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(Color(0xB808182E))
            .border(BorderStroke(1.dp, JarvisColors.ArcCyan.copy(alpha = 0.34f)), shape)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = JarvisColors.Slate100,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = JarvisColors.Slate200,
            maxLines = 1
        )
    }
}
