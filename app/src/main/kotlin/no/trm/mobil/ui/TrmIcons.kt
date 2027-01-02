package no.trm.mobil.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * Kompakte 24×24 Material-vektorikoner definert direkte for å slippe hele
 * `material-icons-extended`-avhengigheten (~8–10 MB besparelse i APK).
 */
object TrmIcons {

    val Pause: ImageVector by lazy {
        vectorIcon(
            name = "Pause",
            pathData = "M6,19h4L10,5L6,5v14zM14,5v14h4L18,5h-4z"
        )
    }

    val Stop: ImageVector by lazy {
        vectorIcon(
            name = "Stop",
            pathData = "M6,6h12v12H6z"
        )
    }

    val SkipNext: ImageVector by lazy {
        vectorIcon(
            name = "SkipNext",
            pathData = "M6,18l8.5,-6L6,6v12zM16,6v12h2V6h-2z"
        )
    }

    val SkipPrevious: ImageVector by lazy {
        vectorIcon(
            name = "SkipPrevious",
            pathData = "M6,6h2v12L6,18zM9.5,12l8.5,6L18,6z"
        )
    }

    val Remove: ImageVector by lazy {
        vectorIcon(
            name = "Remove",
            pathData = "M19,13H5v-2h14v2z"
        )
    }

    val Smartphone: ImageVector by lazy {
        vectorIcon(
            name = "Smartphone",
            pathData = "M17,1.01L7,1c-1.1,0 -2,0.9 -2,2v18c0,1.1 0.9,2 2,2h10c1.1,0 2,-0.9 2,-2V3c0,-1.1 -0.9,-1.99 -2,-1.99zM17,19H7V5h10v14z"
        )
    }

    val Speaker: ImageVector by lazy {
        vectorIcon(
            name = "Speaker",
            pathData = "M17,2H7c-1.1,0 -2,0.9 -2,2v16c0,1.1 0.9,2 2,2h10c1.1,0 2,-0.9 2,-2V4c0,-1.1 -0.9,-2 -2,-2zM12,4c1.1,0 2,0.9 2,2s-0.9,2 -2,2 -2,-0.9 -2,-2 0.9,-2 2,-2zM12,20c-2.76,0 -5,-2.24 -5,-5s2.24,-5 5,-5 5,2.24 5,5 -2.24,5 -5,5zM12,12c-1.66,0 -3,1.34 -3,3s1.34,3 3,3 3,-1.34 3,-3 -1.34,-3 -3,-3z"
        )
    }

    val QrCodeScanner: ImageVector by lazy {
        vectorIcon(
            name = "QrCodeScanner",
            pathData = "M9.5,6.5v3h-3v-3h3M11,5L5,5v6h6L11,5zM9.5,14.5v3h-3v-3h3M11,13L5,13v6h6v-6zM17.5,6.5v3h-3v-3h3M19,5h-6v6h6L19,5zM13,13h1.5v1.5L13,14.5zM14.5,14.5L16,14.5L16,16h-1.5zM16,13h1.5v1.5L16,14.5zM13,16h1.5v1.5L13,17.5zM14.5,17.5L16,17.5L16,19h-1.5zM16,16h1.5v1.5L16,17.5zM17.5,14.5L19,14.5L19,16h-1.5zM17.5,17.5L19,17.5L19,19h-1.5zM22,7h-2V4h-3V2h5v5zM22,22v-5h-2v3h-3v2h5zM2,22h5v-2H4v-3H2v5zM2,2v5h2V4h3V2H2z"
        )
    }

    val Bluetooth: ImageVector by lazy {
        vectorIcon(
            name = "Bluetooth",
            pathData = "M17.71,7.71L12,2h-1v7.59L6.41,5 5,6.41 10.59,12 5,17.59 6.41,19 11,14.41V22h1l5.71,-5.71 -4.3,-4.29 4.3,-4.29zM13,5.83l1.88,1.88L13,9.59V5.83zM14.88,16.29L13,18.17v-3.76l1.88,1.88z"
        )
    }

    val PowerSettingsNew: ImageVector by lazy {
        vectorIcon(
            name = "PowerSettingsNew",
            pathData = "M13,3h-2v10h2L13,3zM17.83,5.17l-1.42,1.42C17.99,7.86 19,9.81 19,12c0,3.87 -3.13,7 -7,7s-7,-3.13 -7,-7c0,-2.19 1.01,-4.14 2.58,-5.42L6.17,5.17C4.23,6.82 3,9.26 3,12c0,4.97 4.03,9 9,9s9,-4.03 9,-9c0,-2.74 -1.23,-5.18 -3.17,-6.83z"
        )
    }

    val QueueMusic: ImageVector by lazy {
        vectorIcon(
            name = "QueueMusic",
            pathData = "M15,6H3v2h12V6zM15,10H3v2h12V10zM3,16h8v-2H3V16zM17,6v8.18c-0.31,-0.11 -0.65,-0.18 -1,-0.18 -1.66,0 -3,1.34 -3,3s1.34,3 3,3 3,-1.34 3,-3V8h3V6H17z"
        )
    }

    val MenuBook: ImageVector by lazy {
        vectorIcon(
            name = "MenuBook",
            pathData = "M21,5c-1.11,-0.35 -2.33,-0.5 -3.5,-0.5 -1.95,0 -4.05,0.4 -5.5,1.5 -1.45,-1.1 -3.55,-1.5 -5.5,-1.5S2.45,4.9 1,6v14.65c0,0.25 0.25,0.5 0.5,0.5 0.1,0 0.15,-0.05 0.25,-0.05C3.1,20.45 5.05,20 6.5,20c1.95,0 4.05,0.4 5.5,1.5 1.35,-0.85 3.8,-1.5 5.5,-1.5 1.65,0 3.35,0.3 4.75,1.05 0.1,0.05 0.15,0.05 0.25,0.05 0.25,0 0.5,-0.25 0.5,-0.5V6c-0.6,-0.45 -1.25,-0.75 -2,-1zM21,18.5c-1.1,-0.35 -2.3,-0.5 -3.5,-0.5 -1.7,0 -4.15,0.65 -5.5,1.5V8c1.35,-0.85 3.8,-1.5 5.5,-1.5 1.2,0 2.4,0.15 3.5,0.5v11.5z"
        )
    }

    val SwapHoriz: ImageVector by lazy {
        vectorIcon(
            name = "SwapHoriz",
            pathData = "M6.99,11L3,15l3.99,4v-3H14v-2H6.99v-3zM21,9l-3.99,-4v3H10v2h7.01v3L21,9z"
        )
    }

    val Tune: ImageVector by lazy {
        vectorIcon(
            name = "Tune",
            pathData = "M3,17v2h6v-2L3,17zM3,5v2h10L13,5L3,5zM13,21v-2h8v-2h-8v-2h-2v6h2zM7,9v2L3,11v2h4v2h2L9,9L7,9zM21,13v-2L11,11v2h10zM15,9h2L17,7h4L21,5h-4L17,3h-2v6z"
        )
    }

    val ChevronRight: ImageVector by lazy {
        vectorIcon(
            name = "ChevronRight",
            pathData = "M10,6L8.59,7.41 13.17,12l-4.58,4.59L10,18l6,-6z"
        )
    }

    val Folder: ImageVector by lazy {
        vectorIcon(
            name = "Folder",
            pathData = "M10,4H4c-1.1,0 -1.99,0.9 -1.99,2L2,18c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V8c0,-1.1 -0.9,-2 -2,-2h-8l-2,-2z"
        )
    }

    val GraphicEq: ImageVector by lazy {
        vectorIcon(
            name = "GraphicEq",
            pathData = "M7,18h2L9,6L7,6v12zM11,22h2L13,2h-2v20zM3,14h2v-4L3,10v4zM15,18h2L17,6h-2v12zM19,10v4h2v-4h-2z"
        )
    }

    val Explore: ImageVector by lazy {
        vectorIcon(
            name = "Explore",
            pathData = "M12,10.9c-0.61,0 -1.1,0.49 -1.1,1.1s0.49,1.1 1.1,1.1c0.61,0 1.1,-0.49 1.1,-1.1s-0.49,-1.1 -1.1,-1.1zM12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM14.19,14.19L6,18l3.81,-8.19L18,6l-3.81,8.19z"
        )
    }

    val Check: ImageVector by lazy {
        vectorIcon(
            name = "Check",
            pathData = "M9,16.17L4.83,12l-1.42,1.41L9,19 21,7l-1.41,-1.41z"
        )
    }

    val CheckCircle: ImageVector by lazy {
        vectorIcon(
            name = "CheckCircle",
            pathData = "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM10,17l-5,-5 1.41,-1.41L10,14.17l7.59,-7.59L19,8l-9,9z"
        )
    }

    val Sort: ImageVector by lazy {
        vectorIcon(
            name = "Sort",
            pathData = "M3,18h6v-2L3,16v2zM3,6v2h18L21,6L3,6zM3,13h12v-2L3,11v2z"
        )
    }

    val Public: ImageVector by lazy {
        vectorIcon(
            name = "Public",
            pathData = "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM11,19.93c-3.95,-0.49 -7,-3.85 -7,-7.93 0,-0.62 0.08,-1.21 0.21,-1.79L9,15v1c0,1.1 0.9,2 2,2v1.93zM17.9,17.39c-0.26,-0.81 -1,-1.39 -1.9,-1.39h-1v-3c0,-0.55 -0.45,-1 -1,-1H8v-2h2c0.55,0 1,-0.45 1,-1V7h2c1.1,0 2,-0.9 2,-2v-0.41c2.93,1.19 5,4.06 5,7.41 0,2.08 -0.8,3.97 -2.1,5.39z"
        )
    }

    val ExpandMore: ImageVector by lazy {
        vectorIcon(
            name = "ExpandMore",
            pathData = "M16.59,8.59L12,13.17 7.41,8.59 6,10l6,6 6,-6z"
        )
    }

    val ExpandLess: ImageVector by lazy {
        vectorIcon(
            name = "ExpandLess",
            pathData = "M12,8l-6,6 1.41,1.41L12,10.83l4.59,4.58L18,14z"
        )
    }

    val Star: ImageVector by lazy {
        vectorIcon(
            name = "Star",
            pathData = "M12,17.27L18.18,21l-1.64,-7.03L22,9.24l-7.19,-0.61L12,2 9.19,8.63 2,9.24l5.46,4.73L5.82,21z"
        )
    }

    val StarOutline: ImageVector by lazy {
        vectorIcon(
            name = "StarOutline",
            pathData = "M22,9.24l-7.19,-0.62L12,2 9.19,8.63 2,9.24l5.46,4.73L5.82,21 12,17.27 18.18,21l-1.63,-7.03L22,9.24zM12,15.4l-3.76,2.27 1,-4.28 -3.32,-2.88 4.38,-0.38L12,6.1l1.71,4.04 4.38,0.38 -3.32,2.88 1,4.28L12,15.4z"
        )
    }

    val Archive: ImageVector by lazy {
        vectorIcon(
            name = "Archive",
            pathData = "M20.54,5.23l-1.39,-1.68C18.88,3.21 18.47,3 18,3H6c-0.47,0 -0.88,0.21 -1.16,0.55L3.46,5.23C3.17,5.57 3,6.02 3,6.5V19c0,1.1 0.9,2 2,2h14c1.1,0 2,-0.9 2,-2V6.5c0,-0.48 -0.17,-0.93 -0.46,-1.27zM12,17.5L6.5,12H10v-2h4v2h3.5L12,17.5zM5.12,5l0.81,-1h12l0.94,1H5.12z"
        )
    }

    val Unarchive: ImageVector by lazy {
        vectorIcon(
            name = "Unarchive",
            pathData = "M20.55,5.22l-1.39,-1.68C18.88,3.21 18.47,3 18,3H6c-0.47,0 -0.88,0.21 -1.15,0.55L3.46,5.22C3.17,5.57 3,6.01 3,6.5V19c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2V6.5c0,-0.49 -0.17,-0.93 -0.45,-1.28zM12,9.5l5.5,5.5H14v2h-4v-2H6.5L12,9.5zM5.12,5l0.82,-1h12l0.93,1H5.12z"
        )
    }

    val PlaylistAdd: ImageVector by lazy {
        vectorIcon(
            name = "PlaylistAdd",
            pathData = "M14,10H3v2h11V10zM14,6H3v2h11V6zM18,14v-4h-2v4h-4v2h4v4h2v-4h4v-2H18zM3,16h7v-2H3V16z"
        )
    }

    val QueuePlayNext: ImageVector by lazy {
        vectorIcon(
            name = "QueuePlayNext",
            pathData = "M21,3H3c-1.11,0 -2,0.89 -2,2v12c0,1.1 0.89,2 2,2h5v2h8v-2h2v-2H3V5h18v8h2V5c0,-1.11 -0.9,-2 -2,-2zM13,10V7h-2v3H8v2h3v3h2v-3h3v-2H13zM24,18l-4.5,4.5L18,21l3,-3 -3,-3 1.5,-1.5L24,18z"
        )
    }

    val DeleteOutline: ImageVector by lazy {
        vectorIcon(
            name = "DeleteOutline",
            pathData = "M6,19c0,1.1 0.9,2 2,2h8c1.1,0 2,-0.9 2,-2V7H6v12zM8,9h8v10H8V9zM15.5,4l-1,-1h-5l-1,1H5v2h14V4z"
        )
    }

    val ArrowUpward: ImageVector by lazy {
        vectorIcon(
            name = "ArrowUpward",
            pathData = "M4,12l1.41,1.41L11,7.83V20h2V7.83l5.58,5.59L20,12l-8,-8 -8,8z"
        )
    }

    val ArrowDownward: ImageVector by lazy {
        vectorIcon(
            name = "ArrowDownward",
            pathData = "M20,12l-1.41,-1.41L13,16.17V4h-2v12.17l-5.58,-5.59L4,12l8,8 8,-8z"
        )
    }

    val VerticalAlignTop: ImageVector by lazy {
        vectorIcon(
            name = "VerticalAlignTop",
            pathData = "M8,11h3v10h2V11h3l-4,-4 -4,4zM4,3v2h16V3H4z"
        )
    }

    val Notes: ImageVector by lazy {
        vectorIcon(
            name = "Notes",
            pathData = "M3,18h12v-2H3v2zM3,6v2h18V6H3zM3,13h18v-2H3v2z"
        )
    }

    val CheckCircleOutline: ImageVector by lazy {
        vectorIcon(
            name = "CheckCircleOutline",
            pathData = "M16.59,7.58L10,14.17l-3.59,-3.58L5,12l5,5 8,-8zM12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM12,20c-4.42,0 -8,-3.58 -8,-8s3.58,-8 8,-8 8,3.58 8,8 -3.58,8 -8,8z"
        )
    }

    val ErrorOutline: ImageVector by lazy {
        vectorIcon(
            name = "ErrorOutline",
            pathData = "M11,15h2v2h-2v-2zM11,7h2v6h-2V7zM11.99,2C6.47,2 2,6.48 2,12s4.47,10 9.99,10C17.52,22 22,17.52 22,12S17.52,2 11.99,2zM12,20c-4.42,0 -8,-3.58 -8,-8s3.58,-8 8,-8 8,3.58 8,8 -3.58,8 -8,8z"
        )
    }

    val CreateNewFolder: ImageVector by lazy {
        vectorIcon(
            name = "CreateNewFolder",
            pathData = "M20,6h-8l-2,-2H4c-1.11,0 -1.99,0.89 -1.99,2L2,18c0,1.11 0.89,2 2,2h16c1.11,0 2,-0.89 2,-2V8c0,-1.11 -0.89,-2 -2,-2zM19,14h-3v3h-2v-3h-3v-2h3V9h2v3h3v2z"
        )
    }

    val FilterList: ImageVector by lazy {
        vectorIcon(
            name = "FilterList",
            pathData = "M10,18h4v-2h-4v2zM3,6v2h18V6H3zM6,13h12v-2H6v2z"
        )
    }

    val History: ImageVector by lazy {
        vectorIcon(
            name = "History",
            pathData = "M13,3c-4.97,0 -9,4.03 -9,9H1l3.89,3.89 0.07,0.14L9,12H6c0,-3.87 3.13,-7 7,-7s7,3.13 7,7 -3.13,7 -7,7c-1.93,0 -3.68,-0.79 -4.94,-2.06l-1.42,1.42C8.27,19.99 10.51,21 13,21c4.97,0 9,-4.03 9,-9s-4.03,-9 -9,-9zM12,8v5l4.28,2.54 0.72,-1.21 -3.5,-2.08V8H12z"
        )
    }

    val Edit: ImageVector by lazy {
        vectorIcon(
            name = "Edit",
            pathData = "M3,17.25V21h3.75L17.81,9.94l-3.75,-3.75L3,17.25zM20.71,7.04c0.39,-0.39 0.39,-1.02 0,-1.41l-2.34,-2.34c-0.39,-0.39 -1.02,-0.39 -1.41,0l-1.83,1.83 3.75,3.75 1.83,-1.83z"
        )
    }

    val DriveFileMove: ImageVector by lazy {
        vectorIcon(
            name = "DriveFileMove",
            pathData = "M20,6h-8l-2,-2H4c-1.1,0 -1.99,0.9 -1.99,2L2,18c0,1.1 0.9,2 2,2h16c1.1,0 2,-0.9 2,-2V8c0,-1.1 -0.9,-2 -2,-2zM14,18v-3h-4v-4h4V8l5,5 -5,5z"
        )
    }

    val Home: ImageVector by lazy {
        vectorIcon(
            name = "Home",
            pathData = "M10,20v-6h4v6h5v-8h3L12,3 2,12h3v8z"
        )
    }

    val LibraryMusic: ImageVector by lazy {
        vectorIcon(
            name = "LibraryMusic",
            pathData = "M20,2H8c-1.1,0 -2,0.9 -2,2v12c0,1.1 0.9,2 2,2h12c1.1,0 2,-0.9 2,-2V4c0,-1.1 -0.9,-2 -2,-2zM18,7h-3v5.5c0,1.38 -1.12,2.5 -2.5,2.5S10,13.88 10,12.5s1.12,-2.5 2.5,-2.5c0.57,0 1.08,0.19 1.5,0.51V5h4v2zM4,6H2v14c0,1.1 0.9,2 2,2h14v-2H4V6z"
        )
    }

    val Radio: ImageVector by lazy {
        vectorIcon(
            name = "Radio",
            pathData = "M3.24,6.15C2.51,6.43 2,7.17 2,8v12c0,1.1 0.89,2 2,2h16c1.11,0 2,-0.9 2,-2V8c0,-1.11 -0.89,-2 -2,-2H8.3l8.26,-3.34L15.88,1 3.24,6.15zM7,20c-1.66,0 -3,-1.34 -3,-3s1.34,-3 3,-3 3,1.34 3,3 -1.34,3 -3,3zM20,12h-2v-2h-2v2H4V8h16v4z"
        )
    }

    val Podcasts: ImageVector by lazy {
        vectorIcon(
            name = "Podcasts",
            pathData = "M12,12c-1.1,0 -2,0.9 -2,2s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2zM12,6c-4.42,0 -8,3.58 -8,8 0,2.95 1.61,5.53 4,6.91l1,-1.74C7.21,18.14 6,16.21 6,14c0,-3.31 2.69,-6 6,-6s6,2.69 6,6c0,2.21 -1.21,4.14 -3,5.17l1,1.74c2.39,-1.38 4,-3.96 4,-6.91 0,-4.42 -3.58,-8 -8,-8zM12,10c-2.21,0 -4,1.79 -4,4 0,1.48 0.81,2.77 2,3.46l1,-1.73c-0.6,-0.35 -1,-0.99 -1,-1.73 0,-1.1 0.9,-2 2,-2s2,0.9 2,2c0,0.74 -0.4,1.38 -1,1.73l1,1.73c1.19,-0.69 2,-1.98 2,-3.46 0,-2.21 -1.79,-4 -4,-4zM11,17h2v5h-2z"
        )
    }

    val Bedtime: ImageVector by lazy {
        vectorIcon(
            name = "Bedtime",
            pathData = "M12.34,2.02C6.59,1.82 2,6.42 2,12c0,5.52 4.48,10 10,10 3.71,0 6.93,-2.02 8.66,-5.02 -7.51,-0.25 -12.09,-8.43 -8.32,-14.96z"
        )
    }

    val Shuffle: ImageVector by lazy {
        vectorIcon(
            name = "Shuffle",
            pathData = "M10.59,9.17L5.41,4 4,5.41l5.17,5.17 1.42,-1.41zM14.5,4l2.04,2.04L4,18.59 5.41,20 17.96,7.46 20,9.5V4h-5.5zM14.83,13.41l-1.41,1.41 3.13,3.13L14.5,20H20v-5.5l-2.04,2.04 -3.13,-3.13z"
        )
    }

    val Repeat: ImageVector by lazy {
        vectorIcon(
            name = "Repeat",
            pathData = "M7,7h10v3l4,-4 -4,-4v3H5v6h2V7zM17,17H7v-3l-4,4 4,4v-3h12v-6h-2v4z"
        )
    }

    val RepeatOne: ImageVector by lazy {
        vectorIcon(
            name = "RepeatOne",
            pathData = "M7,7h10v3l4,-4 -4,-4v3H5v6h2V7zM17,17H7v-3l-4,4 4,4v-3h12v-6h-2v4zM13,15V9h-1l-2,1v1h1.5v4H13z"
        )
    }

    val Favorite: ImageVector by lazy {
        vectorIcon(
            name = "Favorite",
            pathData = "M12,21.35l-1.45,-1.32C5.4,15.36 2,12.28 2,8.5 2,5.42 4.42,3 7.5,3c1.74,0 3.41,0.81 4.5,2.09C13.09,3.81 14.76,3 16.5,3 19.58,3 22,5.42 22,8.5c0,3.78 -3.4,6.86 -8.55,11.54L12,21.35z"
        )
    }

    val FavoriteBorder: ImageVector by lazy {
        vectorIcon(
            name = "FavoriteBorder",
            pathData = "M16.5,3c-1.74,0 -3.41,0.81 -4.5,2.09C10.91,3.81 9.24,3 7.5,3 4.42,3 2,5.42 2,8.5c0,3.78 3.4,6.86 8.55,11.54L12,21.35l1.45,-1.32C18.6,15.36 22,12.28 22,8.5 22,5.42 19.58,3 16.5,3zM12.1,18.55l-0.1,0.1 -0.1,-0.1C7.14,14.24 4,11.39 4,8.5 4,6.5 5.5,5 7.5,5c1.54,0 3.04,0.99 3.57,2.36h1.87C13.46,5.99 14.96,5 16.5,5c2,0 3.5,1.5 3.5,3.5 0,2.89 -3.14,5.74 -7.9,10.05z"
        )
    }

    val Link: ImageVector by lazy {
        vectorIcon(
            name = "Link",
            pathData = "M3.9,12c0,-1.71 1.39,-3.1 3.1,-3.1h4V7H7c-2.76,0 -5,2.24 -5,5s2.24,5 5,5h4v-1.9H7c-1.71,0 -3.1,-1.39 -3.1,-3.1zM8,13h8v-2H8v2zM17,7h-4v1.9h4c1.71,0 3.1,1.39 3.1,3.1s-1.39,3.1 -3.1,3.1h-4V17h4c2.76,0 5,-2.24 5,-5s-2.24,-5 -5,-5z"
        )
    }

    val InfoOutline: ImageVector by lazy {
        vectorIcon(
            name = "InfoOutline",
            pathData = "M11,7h2v2h-2zM11,11h2v6h-2zM12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM12,20c-4.41,0 -8,-3.59 -8,-8s3.59,-8 8,-8 8,3.59 8,8 -3.59,8 -8,8z"
        )
    }

    val Person: ImageVector by lazy {
        vectorIcon(
            name = "Person",
            pathData = "M12,12c2.21,0 4,-1.79 4,-4s-1.79,-4 -4,-4 -4,1.79 -4,4 1.79,4 4,4zM12,14c-2.67,0 -8,1.34 -8,4v2h16v-2c0,-2.66 -5.33,-4 -8,-4z"
        )
    }

    val Album: ImageVector by lazy {
        vectorIcon(
            name = "Album",
            pathData = "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM12,16.5c-2.49,0 -4.5,-2.01 -4.5,-4.5S9.51,7.5 12,7.5s4.5,2.01 4.5,4.5 -2.01,4.5 -4.5,4.5zM12,11c-0.55,0 -1,0.45 -1,1s0.45,1 1,1 1,-0.45 1,-1 -0.45,-1 -1,-1z"
        )
    }

    // Crisp 24dp brand and service vector marks for Beta 9 frosted-glass source cards
    val TidalMark: ImageVector by lazy {
        vectorIcon(
            name = "TidalMark",
            pathData = "M5.5,6.5L8.25,9.25L5.5,12L2.75,9.25zM12,6.5L14.75,9.25L12,12L9.25,9.25zM18.5,6.5L21.25,9.25L18.5,12L15.75,9.25zM12,13L14.75,15.75L12,18.5L9.25,15.75z"
        )
    }

    val SpotifyMark: ImageVector by lazy {
        vectorIcon(
            name = "SpotifyMark",
            pathData = "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2z" +
                "M6.35,9.15C10.15,8.0 14.65,8.3 17.95,10.25C18.38,10.5 18.52,11.06 18.26,11.49C18.0,11.92 17.45,12.06 17.02,11.8C14.12,10.08 10.15,9.82 6.87,10.82C6.4,10.96 5.9,10.7 5.76,10.23C5.62,9.76 5.88,9.29 6.35,9.15z" +
                "M7.15,12.55C10.3,11.62 13.95,11.92 16.75,13.52C17.12,13.73 17.25,14.2 17.04,14.57C16.83,14.94 16.36,15.07 15.99,14.86C13.52,13.44 10.32,13.18 7.58,13.99C7.17,14.11 6.74,13.88 6.62,13.47C6.5,13.06 6.74,12.67 7.15,12.55z" +
                "M7.95,15.7C10.48,14.98 13.42,15.22 15.62,16.52C15.94,16.71 16.05,17.12 15.86,17.44C15.67,17.76 15.26,17.87 14.94,17.68C13.02,16.54 10.44,16.33 8.32,16.94C7.96,17.04 7.59,16.84 7.49,16.48C7.39,16.12 7.59,15.8 7.95,15.7z",
            pathFillType = PathFillType.EvenOdd
        )
    }

    val PocketCastsMark: ImageVector by lazy {
        vectorIcon(
            name = "PocketCastsMark",
            pathData = "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2z" +
                "M12,18.8C8.24,18.8 5.2,15.76 5.2,12C5.2,8.24 8.24,5.2 12,5.2C15.76,5.2 18.8,8.24 18.8,12C18.8,12.5 18.4,12.9 17.9,12.9C17.4,12.9 17.0,12.5 17.0,12C17.0,9.24 14.76,7.0 12,7.0C9.24,7.0 7.0,9.24 7.0,12C7.0,14.76 9.24,17.0 12,17.0C12.5,17.0 12.9,17.4 12.9,17.9C12.9,18.4 12.5,18.8 12,18.8z" +
                "M12,15.8C9.9,15.8 8.2,14.1 8.2,12C8.2,9.9 9.9,8.2 12,8.2C14.1,8.2 15.8,9.9 15.8,12C15.8,12.47 15.42,12.85 14.95,12.85C14.48,12.85 14.1,12.47 14.1,12C14.1,10.84 13.16,9.9 12,9.9C10.84,9.9 9.9,10.84 9.9,12C9.9,13.16 10.84,14.1 12,14.1C12.47,14.1 12.85,14.48 12.85,14.95C12.85,15.42 12.47,15.8 12,15.8z",
            pathFillType = PathFillType.EvenOdd
        )
    }

    val StorytelMark: ImageVector by lazy {
        vectorIcon(
            name = "StorytelMark",
            pathData = "M12.4,3.2C17.15,3.2 20.8,6.75 20.8,11.3C20.8,15.85 17.15,19.4 12.4,19.4C10.65,19.4 9.02,18.92 7.66,18.08L4.1,19.85L5.52,16.15C4.55,14.8 4.0,13.12 4.0,11.3C4.0,6.75 7.65,3.2 12.4,3.2z"
        )
    }

    val YouTubeMusicMark: ImageVector by lazy {
        vectorIcon(
            name = "YouTubeMusicMark",
            pathData = "M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2z" +
                "M12,5.6C8.47,5.6 5.6,8.47 5.6,12C5.6,15.53 8.47,18.4 12,18.4C15.53,18.4 18.4,15.53 18.4,12C18.4,8.47 15.53,5.6 12,5.6z" +
                "M12,6.8C9.13,6.8 6.8,9.13 6.8,12C6.8,14.87 9.13,17.2 12,17.2C14.87,17.2 17.2,14.87 17.2,12C17.2,9.13 14.87,6.8 12,6.8z" +
                "M10.3,9.2L15.2,12L10.3,14.8z",
            pathFillType = PathFillType.EvenOdd
        )
    }

    val RadioWavesMark: ImageVector by lazy {
        vectorIcon(
            name = "RadioWavesMark",
            pathData = "M12,10C10.9,10 10,10.9 10,12s0.9,2 2,2 2,-0.9 2,-2 -0.9,-2 -2,-2z" +
                "M7.76,7.76C6.67,8.85 6,10.35 6,12s0.67,3.15 1.76,4.24l1.41,-1.41C8.45,14.11 8,13.11 8,12s0.45,-2.11 1.17,-2.83L7.76,7.76z" +
                "M16.24,7.76l-1.41,1.41C15.55,9.89 16,10.89 16,12s-0.45,2.11 -1.17,2.83l1.41,1.41C17.33,15.15 18,13.65 18,12s-0.67,-3.15 -1.76,-4.24z" +
                "M4.93,4.93C3.12,6.74 2,9.24 2,12s1.12,5.26 2.93,7.07l1.41,-1.41C4.9,16.22 4,14.22 4,12s0.9,-4.22 2.34,-5.66L4.93,4.93z" +
                "M19.07,4.93l-1.41,1.41C19.1,7.78 20,9.78 20,12s-0.9,4.22 -2.34,5.66l1.41,1.41C20.88,17.26 22,14.76 22,12s-1.12,-5.26 -2.93,-7.07z"
        )
    }

    val Bookmark: ImageVector by lazy {
        vectorIcon(
            name = "Bookmark",
            pathData = "M17,3H7c-1.1,0 -1.99,0.9 -1.99,2L5,21l7,-3 7,3V5c0,-1.1 -0.9,-2 -2,-2z"
        )
    }

    /**
     * Authentic wide geometric NRK brand mark (42x16 viewport):
     * left vertical stem + curved-shoulder diagonal bar of 'n',
     * vertical stem + floating circular dot of 'r',
     * and vertical stem + bold chevron of 'k'.
     */
    val NrkLogoMark: ImageVector by lazy {
        ImageVector.Builder(
            name = "NrkLogoMark",
            defaultWidth = 42.dp,
            defaultHeight = 16.dp,
            viewportWidth = 42f,
            viewportHeight = 16f
        ).addPath(
            pathData = addPathNodes(
                "M0,0.8H5.13V15.46H0Z" +
                    "M5.58,0.8H8.85C10.35,0.8 11.35,1.65 11.7,3.3L14.44,15.46H8.88L5.58,0.8Z" +
                    "M14.84,0.8H19.97V15.46H14.84Z" +
                    "M23.3,0.54C24.885,0.54 26.17,1.825 26.17,3.41C26.17,4.995 24.885,6.28 23.3,6.28C21.715,6.28 20.43,4.995 20.43,3.41C20.43,1.825 21.715,0.54 23.3,0.54Z" +
                    "M26.62,0.8H31.72V15.46H26.62Z" +
                    "M36.45,0.8H42L37.72,8.13L42,15.46H36.45L32.65,9.15Q31.8,8.13 32.65,7.11L36.45,0.8Z"
            ),
            fill = SolidColor(Color.Black)
        ).build()
    }

    private fun vectorIcon(
        name: String,
        pathData: String,
        pathFillType: PathFillType = PathFillType.NonZero
    ): ImageVector {
        return ImageVector.Builder(
            name = name,
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).addPath(
            pathData = addPathNodes(pathData),
            pathFillType = pathFillType,
            fill = SolidColor(Color.Black)
        ).build()
    }
}
