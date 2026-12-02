package it.volley.ostellato.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Volley Ostellato "Gialloblù" color tokens, mirroring https://volleyostellato.com.
 *
 * The website pairs deep midnight/navy chrome (#061527 -> #0A2540) and
 * signature gold accents (#FFD700) with crisp light-mode content bands
 * (#F4F6F9 canvas, #FFFFFF elevated cards, #FFFBEB warm cream highlights).
 */
val VoNavyDeep = Color(0xFF061527)
val VoNavy = Color(0xFF0A2540)
val VoNavyMid = Color(0xFF0A2D5E)
val VoNavySoft = Color(0xFF133A6E)

val VoGold = Color(0xFFFFD700)
val VoGoldBright = Color(0xFFFFEA00)
val VoGoldDark = Color(0xFFB59200)
val VoGoldSoft = Color(0xFFFFFBEB)
val VoGoldBorder = Color(0xFFE6C200)

val VoCanvasLight = Color(0xFFF4F6F9)
val VoSurfaceWhite = Color(0xFFFFFFFF)
val VoSurfaceAlt = Color(0xFFF8FAFC)
val VoTextMuted = Color(0xFF64748B)

// Subtle navy-tinted hairlines (matching rgba(10, 37, 64, 0.08) on the website).
val VoBorderSubtle = Color(0x140A2540)
val VoDividerSubtle = Color(0x1F0A2540)

// Status & forma semantics.
val VoFormaGreen = Color(0xFF15803D)
val VoFormaRed = Color(0xFFD1242F)
val VoSuccessBg = Color(0xFFECFDF5)
val VoSuccessText = Color(0xFF065F46)
val VoSuccessBorder = Color(0xFF10B981)
val VoErrorBg = Color(0xFFFEF2F2)
val VoErrorText = Color(0xFF991B1B)
val VoErrorBorder = Color(0xFFDC2626)

// Dark-mode counterparts (preserves Gialloblù identity if enabled).
val VoDarkCanvas = Color(0xFF061527)
val VoDarkSurface = Color(0xFF0D223B)
val VoDarkSurfaceVariant = Color(0xFF122C4D)
val VoDarkBorder = Color(0x26FFD700)
