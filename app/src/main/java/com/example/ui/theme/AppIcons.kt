package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

/**
 * Lightweight Material vector icons used across the app so we do not bundle
 * the 30MB material-icons-extended library (11,400+ unused icon classes) in release AABs.
 */
object AppIcons {

    private fun icon(
        name: String,
        pathData: String,
        autoMirror: Boolean = false
    ): ImageVector {
        val nodes = PathParser().parsePathString(pathData).toNodes()
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f,
            autoMirror = autoMirror
        ).addPath(
            pathData = nodes,
            pathFillType = PathFillType.NonZero,
            fill = SolidColor(Color.Black)
        ).build()
    }

    val AccountBalance: ImageVector by lazy {
        icon(
            "AccountBalance",
            "M4,10h3v7H4V10z M10.5,10h3v7h-3V10z M2,19v3h20v-3H2z M17,10h3v7h-3V10z M11.5,1L2,6v2h20V6L11.5,1z"
        )
    }

    val AccountBalanceOutlined: ImageVector by lazy {
        icon(
            "AccountBalanceOutlined",
            "M6.5,10h-2v7h2V10z M12.5,10h-2v7h2V10z M21,19H2v2h19V19z M18.5,10h-2v7h2V10z M11.5,3.26L16.71,6H6.29L11.5,3.26 M11.5,1L2,6v2h19V6L11.5,1L11.5,1z"
        )
    }

    val Block: ImageVector by lazy {
        icon(
            "Block",
            "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2z M4,12c0,-4.42 3.58,-8 8,-8 1.85,0 3.55,0.63 4.9,1.69L5.69,16.9C4.63,15.55 4,13.85 4,12z M12,20c-1.85,0 -3.55,-0.63 -4.9,-1.69L18.31,7.1C19.37,8.45 20,10.15 20,12c0,4.42 -3.58,8 -8,8z"
        )
    }

    val BookmarkAdd: ImageVector by lazy {
        icon(
            "BookmarkAdd",
            "M21,7h-2v2h-2V7h-2V5h2V3h2v2h2V7z M19,21l-7,-3l-7,3V5c0,-1.1 0.9,-2 2,-2h7c-0.63,0.84 -1,1.87 -1,3c0,2.76 2.24,5 5,5c0.34,0 0.68,-0.03 1,-0.1V21z"
        )
    }

    val BookmarkBorder: ImageVector by lazy {
        icon(
            "BookmarkBorder",
            "M17,3H7c-1.1,0 -1.99,0.9 -1.99,2L5,21l7,-3 7,3V5c0,-1.1 -0.9,-2 -2,-2z M17,18l-5,-2.18L7,18V5h10v13z"
        )
    }

    val Bookmarks: ImageVector by lazy {
        icon(
            "Bookmarks",
            "M19,18l2,1V3c0,-1.1 -0.9,-2 -2,-2H8.99C7.89,1 7,1.9 7,3h10c1.1,0 2,0.9 2,2v13z M15,5H5c-1.1,0 -2,0.9 -2,2v16l7,-3 7,3V7c0,-1.1 -0.9,-2 -2,-2z"
        )
    }

    val BookmarksOutlined: ImageVector by lazy {
        icon(
            "BookmarksOutlined",
            "M15,7v12.97l-4.21,-1.81 -0.79,-0.34 -0.79,0.34L5,19.97V7h10m4,-6H8.99C7.89,1 7,1.9 7,3h10c1.1,0 2,0.9 2,2v13l2,1V3c0,-1.1 -0.9,-2 -2,-2z M15,5H5c-1.1,0 -2,0.9 -2,2v16l7,-3 7,3V7c0,-1.1 -0.9,-2 -2,-2z"
        )
    }

    val Calculate: ImageVector by lazy {
        icon(
            "Calculate",
            "M19,3H5C3.9,3 3,3.9 3,5v14c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V5C21,3.9 20.1,3 19,3z M13.03,7.06L14.09,6l1.41,1.41L16.91,6l1.06,1.06l-1.41,1.41l1.41,1.41l-1.06,1.06L15.5,9.54l-1.41,1.41l-1.06,-1.06l1.41,-1.41L13.03,7.06z M6.25,7.72h5v1.5h-5V7.72z M11.5,16h-2v2H8v-2H6v-1.5h2v-2h1.5v2h2V16z M18,17.25h-5v-1.5h5V17.25z M18,14.75h-5v-1.5h5V14.75z"
        )
    }

    val CalculateOutlined: ImageVector by lazy {
        icon(
            "CalculateOutlined",
            "M19,3H5C3.9,3 3,3.9 3,5v14c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V5C21,3.9 20.1,3 19,3z M19,19H5V5h14V19z M6.25,7.72h5v1.5h-5V7.72z M13,15.75h5v1.5h-5V15.75z M13,13.25h5v1.5h-5V13.25z M8,18h1.5v-2h2v-1.5h-2v-2H8v2H6V16h2V18z M14.09,10.95l1.41,-1.41l1.41,1.41l1.06,-1.06l-1.41,-1.42l1.41,-1.41L16.91,6L15.5,7.41L14.09,6l-1.06,1.06l1.41,1.41l-1.41,1.42L14.09,10.95z"
        )
    }

    val CloudDone: ImageVector by lazy {
        icon(
            "CloudDone",
            "M19.35,10.04C18.67,6.59 15.64,4 12,4 9.11,4 6.6,5.64 5.35,8.04 2.34,8.36 0,10.91 0,14c0,3.31 2.69,6 6,6h13c2.76,0 5,-2.24 5,-5 0,-2.64 -2.05,-4.78 -4.65,-4.96z M10,17l-3.5,-3.5 1.41,-1.41L10,14.17 15.18,9l1.41,1.41L10,17z"
        )
    }

    val CloudOff: ImageVector by lazy {
        icon(
            "CloudOff",
            "M19.35,10.04C18.67,6.59 15.64,4 12,4c-1.48,0 -2.85,0.43 -4.01,1.17l1.46,1.46C10.21,6.23 11.08,6 12,6c3.04,0 5.5,2.46 5.5,5.5v0.5H19c1.66,0 3,1.34 3,3 0,1.13 -0.64,2.11 -1.56,2.62l1.45,1.45C23.16,18.16 24,16.68 24,15c0,-2.64 -2.05,-4.78 -4.65,-4.96z M3,5.27l2.75,2.74C2.56,8.15 0,10.77 0,14c0,3.31 2.69,6 6,6h11.73l2,2L21,20.73 4.27,4 3,5.27z M7.73,10l8,8H6c-2.21,0 -4,-1.79 -4,-4s1.79,-4 4,-4h1.73z"
        )
    }

    val DarkMode: ImageVector by lazy {
        icon(
            "DarkMode",
            "M12,3c-4.97,0 -9,4.03 -9,9s4.03,9 9,9s9,-4.03 9,-9c0,-0.46 -0.04,-0.92 -0.1,-1.36c-0.98,1.37 -2.58,2.26 -4.4,2.26c-2.98,0 -5.4,-2.42 -5.4,-5.4c0,-1.81 0.89,-3.42 2.26,-4.4C12.92,3.04 12.46,3 12,3L12,3z"
        )
    }

    val Download: ImageVector by lazy {
        icon(
            "Download",
            "M5,20h14v-2H5V20z M19,9h-4V3H9v6H5l7,7L19,9z"
        )
    }

    val EmojiEvents: ImageVector by lazy {
        icon(
            "EmojiEvents",
            "M19,5h-2V3H7v2H5C3.9,5 3,5.9 3,7v1c0,2.55 1.92,4.63 4.39,4.94c0.63,1.5 1.98,2.63 3.61,2.96V19H7v2h10v-2h-4v-3.1c1.63,-0.33 2.98,-1.46 3.61,-2.96C19.08,12.63 21,10.55 21,8V7C21,5.9 20.1,5 19,5z M5,8V7h2v3.82C5.84,10.4 5,9.3 5,8z M19,8c0,1.3 -0.84,2.4 -2,2.82V7h2V8z"
        )
    }

    val ErrorOutline: ImageVector by lazy {
        icon(
            "ErrorOutline",
            "M11,15h2v2h-2v-2z M11,7h2v6h-2V7z M11.99,2C6.47,2 2,6.48 2,12s4.47,10 9.99,10C17.52,22 22,17.52 22,12S17.52,2 11.99,2z M12,20c-4.42,0 -8,-3.58 -8,-8s3.58,-8 8,-8 8,3.58 8,8 -3.58,8 -8,8z"
        )
    }

    val ExpandLess: ImageVector by lazy {
        icon(
            "ExpandLess",
            "M12,8l-6,6 1.41,1.41L12,10.83l4.59,4.58L18,14z"
        )
    }

    val ExpandMore: ImageVector by lazy {
        icon(
            "ExpandMore",
            "M16.59,8.59L12,13.17 7.41,8.59 6,10l6,6 6,-6z"
        )
    }

    val LightMode: ImageVector by lazy {
        icon(
            "LightMode",
            "M12,7c-2.76,0 -5,2.24 -5,5s2.24,5 5,5s5,-2.24 5,-5S14.76,7 12,7L12,7z M2,13h2c0.55,0 1,-0.45 1,-1s-0.45,-1 -1,-1H2c-0.55,0 -1,0.45 -1,1S1.45,13 2,13z M20,13h2c0.55,0 1,-0.45 1,-1s-0.45,-1 -1,-1h-2c-0.55,0 -1,0.45 -1,1S19.45,13 20,13z M11,2v2c0,0.55 0.45,1 1,1s1,-0.45 1,-1V2c0,-0.55 -0.45,-1 -1,-1S11,1.45 11,2z M11,20v2c0,0.55 0.45,1 1,1s1,-0.45 1,-1v-2c0,-0.55 -0.45,-1 -1,-1C11.45,19 11,19.45 11,20z M5.99,4.58c-0.39,-0.39 -1.03,-0.39 -1.41,0c-0.39,0.39 -0.39,1.03 0,1.41l1.06,1.06c0.39,0.39 1.03,0.39 1.41,0s0.39,-1.03 0,-1.41L5.99,4.58z M18.36,16.95c-0.39,-0.39 -1.03,-0.39 -1.41,0c-0.39,0.39 -0.39,1.03 0,1.41l1.06,1.06c0.39,0.39 1.03,0.39 1.41,0c0.39,-0.39 0.39,-1.03 0,-1.41L18.36,16.95z M19.42,5.99c0.39,-0.39 0.39,-1.03 0,-1.41c-0.39,-0.39 -1.03,-0.39 -1.41,0l-1.06,1.06c-0.39,0.39 -0.39,1.03 0,1.41s1.03,0.39 1.41,0L19.42,5.99z M7.05,18.36c0.39,-0.39 0.39,-1.03 0,-1.41c-0.39,-0.39 -1.03,-0.39 -1.41,0l-1.06,1.06c-0.39,0.39 -0.39,1.03 0,1.41s1.03,0.39 1.41,0L7.05,18.36z"
        )
    }

    val Logout: ImageVector by lazy {
        icon(
            "Logout",
            "M17,7l-1.41,1.41L18.17,11H8v2h10.17l-2.58,2.58L17,17l5,-5z M4,5h8V3H4c-1.1,0 -2,0.9 -2,2v14c0,1.1 0.9,2 2,2h8v-2H4V5z",
            autoMirror = true
        )
    }

    val OpenInNew: ImageVector by lazy {
        icon(
            "OpenInNew",
            "M19,19H5V5h7V3H5c-1.11,0 -2,0.9 -2,2v14c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2v-7h-2v7z M14,3v2h3.59l-9.83,9.83 1.41,1.41L19,6.41V10h2V3h-7z"
        )
    }

    val PictureAsPdf: ImageVector by lazy {
        icon(
            "PictureAsPdf",
            "M20,2H8c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2V4c0,-1.1 -0.9,-2 -2,-2z M11.5,9.5c0,0.83 -0.67,1.5 -1.5,1.5H9v2H7.5V7H10c0.83,0 1.5,0.67 1.5,1.5v1z M16.5,11.5c0,0.83 -0.67,1.5 -1.5,1.5h-2.5V7H15c0.83,0 1.5,0.67 1.5,1.5v3z M20.5,8.5H19v1h1.5V11H19v2h-1.5V7h3v1.5z M9,9.5h1v-1H9v1z M4,6H2v14c0,1.1 0.9,2 2,2h14v-2H4V6z M14,11.5h1v-3h-1v3z"
        )
    }

    val Restore: ImageVector by lazy {
        icon(
            "Restore",
            "M13,3c-4.97,0 -9,4.03 -9,9H1l3.89,3.89 0.07,0.14L9,12H6c0,-3.87 3.13,-7 7,-7s7,3.13 7,7 -3.13,7 -7,7c-1.93,0 -3.68,-0.79 -4.94,-2.06l-1.42,1.42C8.27,19.99 10.51,21 13,21c4.97,0 9,-4.03 9,-9s-4.03,-9 -9,-9z M12,8v5l4.28,2.54 0.72,-1.21 -3.5,-2.08V8H12z"
        )
    }

    val Savings: ImageVector by lazy {
        icon(
            "Savings",
            "M19.83,7.5l-2.27,-2.27c0.07,-0.42 0.18,-0.81 0.32,-1.15C17.96,3.9 18,3.71 18,3.5C18,2.67 17.33,2 16.5,2c-1.64,0 -3.09,0.79 -4,2l-5,0C4.46,4 2,6.46 2,9.5S4.5,21 4.5,21h5.5v-2h2v2h5.5l1.68,-5.59L22,14.47V7.5H19.83z M13,9H8V7h5V9z M16,11c-0.55,0 -1,-0.45 -1,-1c0,-0.55 0.45,-1 1,-1s1,0.45 1,1C17,10.55 16.55,11 16,11z"
        )
    }

    val SavingsOutlined: ImageVector by lazy {
        icon(
            "SavingsOutlined",
            "M15,10c0,-0.55 0.45,-1 1,-1s1,0.45 1,1c0,0.55 -0.45,1 -1,1S15,10.55 15,10z M8,9h5V7H8V9z M22,7.5v6.97l-2.82,0.94L17.5,21H12v-2h-2v2H4.5C4.5,21 2,12.54 2,9.5S4.46,4 7.5,4l5,0c0.91,-1.21 2.36,-2 4,-2C17.33,2 18,2.67 18,3.5c0,0.21 -0.04,0.4 -0.12,0.58c-0.14,0.34 -0.26,0.73 -0.32,1.15l2.27,2.27H22z M20,9.5h-1L15.5,6c0,-0.65 0.09,-1.29 0.26,-1.91C14.79,4.34 14,5.06 13.67,6L7.5,6C5.57,6 4,7.57 4,9.5c0,1.88 1.22,6.65 2.01,9.5L8,19v-2h6v2l2.01,0l1.55,-5.15L20,13.03V9.5z"
        )
    }

    val Schedule: ImageVector by lazy {
        icon(
            "Schedule",
            "M11.99,2C6.47,2 2,6.48 2,12s4.47,10 9.99,10C17.52,22 22,17.52 22,12S17.52,2 11.99,2z M12,20c-4.42,0 -8,-3.58 -8,-8s3.58,-8 8,-8 8,3.58 8,8 -3.58,8 -8,8z M12.5,7H11v6l5.25,3.15 0.75,-1.23 -4.5,-2.67z"
        )
    }

    val ShowChart: ImageVector by lazy {
        icon(
            "ShowChart",
            "M3.5,18.49l6,-6.01 4,4L22,6.92l-1.41,-1.41 -7.09,7.97 -4,-4L2,16.99z",
            autoMirror = true
        )
    }

    val TrendingUp: ImageVector by lazy {
        icon(
            "TrendingUp",
            "M16,6l2.29,2.29 -4.88,4.88 -4,-4L2,16.59 3.41,18l6,-6 4,4 6.3,-6.29L22,12V6z",
            autoMirror = true
        )
    }

    val Tune: ImageVector by lazy {
        icon(
            "Tune",
            "M3,17v2h6v-2H3z M3,5v2h10V5H3z M13,21v-2h8v-2h-8v-2h-2v6h2z M7,9v2H3v2h4v2h2V9H7z M21,13v-2H11v2h10z M15,9h2V7h4V5h-4V3h-2v6z"
        )
    }

    val Verified: ImageVector by lazy {
        icon(
            "Verified",
            "M23,12l-2.44,-2.79 0.34,-3.69 -3.61,-0.82 -1.89,-3.2L12,2.96 8.6,1.5 6.71,4.69 3.1,5.5 3.44,9.2 1,12l2.44,2.79 -0.34,3.7 3.61,0.82L8.6,22.5l3.4,-1.47 3.4,1.46 1.89,-3.19 3.61,-0.82 -0.34,-3.69L23,12z M10.09,16.72l-3.8,-3.81 1.48,-1.48 2.32,2.33 5.85,-5.87 1.48,1.48 -7.33,7.35z"
        )
    }

    val WarningAmber: ImageVector by lazy {
        icon(
            "WarningAmber",
            "M12,5.99L19.53,19H4.47L12,5.99 M12,2L1,21h22L12,2L12,2z M13,16h-2v2h2V16z M13,10h-2v4h2V10z"
        )
    }

    val WorkspacePremium: ImageVector by lazy {
        icon(
            "WorkspacePremium",
            "M9.68,13.69L12,11.93l2.31,1.76l-0.88,-2.85L15.75,9h-2.84L12,6.19L11.09,9H8.25l2.31,1.84L9.68,13.69z M20,10c0,-4.42 -3.58,-8 -8,-8s-8,3.58 -8,8c0,2.03 0.76,3.87 2,5.28V23l6,-2l6,2v-7.72C19.24,13.87 20,12.03 20,10z M12,4c3.31,0 6,2.69 6,6s-2.69,6 -6,6s-6,-2.69 -6,-6S8.69,4 12,4z M12,19l-4,1.02v-3.1C9.18,17.6 10.54,18 12,18s2.82,-0.4 4,-1.08v3.1L12,19z"
        )
    }
}
