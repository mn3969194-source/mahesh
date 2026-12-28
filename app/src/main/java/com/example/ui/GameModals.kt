package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.SavedRating
import com.example.game.FriendSpec
import com.example.game.PlayerProfile
import com.example.game.parseColorHex
import com.example.ui.theme.AccentGreen
import com.example.ui.theme.AccentGreenDark
import com.example.ui.theme.AccentGreenEnd
import com.example.ui.theme.AccentGreenStart
import com.example.ui.theme.PanelButton
import com.example.ui.theme.PanelDark
import com.example.ui.theme.PanelDarkDeep
import com.example.ui.theme.PanelLine
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryViolet
import com.example.ui.theme.StarYellow
import com.example.ui.theme.TextMuted

@Composable
private fun ModalCard(
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    BackHandler(onBack = onDismiss)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = PanelDark,
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .border(1.dp, PanelLine, RoundedCornerShape(18.dp))
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = title,
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    color = TextMuted,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(14.dp))
                content()
            }
        }
    }
}

@Composable
private fun GradientPrimaryButton(
    text: String,
    onClick: () -> Unit,
    brush: Brush = Brush.horizontalGradient(listOf(PrimaryViolet, PrimaryBlue)),
    textColor: Color = Color.White,
    icon: ImageVector? = null,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(brush)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = textColor, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, color = textColor, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}

@Composable
fun CustomizePlayerModal(
    currentProfile: PlayerProfile,
    onSave: (PlayerProfile) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(currentProfile) { mutableStateOf(currentProfile.name) }
    var shirt by remember(currentProfile) { mutableStateOf(currentProfile.shirt) }
    var pants by remember(currentProfile) { mutableStateOf(currentProfile.pants) }
    var skin by remember(currentProfile) { mutableStateOf(currentProfile.skin) }
    var hair by remember(currentProfile) { mutableStateOf(currentProfile.hair) }

    ModalCard(
        title = stringResource(R.string.player_modal_title),
        subtitle = stringResource(R.string.player_modal_subtitle),
        onDismiss = onDismiss
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Live pixel avatar preview
            Column(
                modifier = Modifier
                    .background(PanelDarkDeep, RoundedCornerShape(12.dp))
                    .border(1.dp, PanelLine, RoundedCornerShape(12.dp))
                    .padding(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Canvas(
                    modifier = Modifier
                        .size(84.dp, 114.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            Brush.verticalGradient(listOf(Color(0xFF263A5C), Color(0xFF182338)))
                        )
                ) {
                    val sx = size.width / 96f
                    val sy = size.height / 128f
                    fun px(x: Float, y: Float, w: Float, h: Float, col: Int) {
                        drawRect(Color(col), Offset(x * sx, y * sy), Size(w * sx, h * sy))
                    }
                    val hairC = parseColorHex(hair, 0xFF2B1D14.toInt())
                    val skinC = parseColorHex(skin, 0xFFE0B090.toInt())
                    val shirtC = parseColorHex(shirt, 0xFF3F7FD6.toInt())
                    val pantsC = parseColorHex(pants, 0xFF2B3550.toInt())

                    px(30f, 14f, 36f, 10f, hairC)
                    px(32f, 24f, 32f, 28f, skinC)
                    px(38f, 34f, 6f, 6f, 0xFF1B1E2B.toInt())
                    px(52f, 34f, 6f, 6f, 0xFF1B1E2B.toInt())
                    px(40f, 35f, 2f, 2f, 0xFFFFFFFF.toInt())
                    px(54f, 35f, 2f, 2f, 0xFFFFFFFF.toInt())
                    px(42f, 45f, 12f, 2f, 0x55000000)
                    px(28f, 52f, 40f, 36f, shirtC)
                    px(14f, 52f, 14f, 14f, shirtC)
                    px(68f, 52f, 14f, 14f, shirtC)
                    px(14f, 66f, 14f, 22f, skinC)
                    px(68f, 66f, 14f, 22f, skinC)
                    px(28f, 88f, 18f, 30f, pantsC)
                    px(50f, 88f, 18f, 30f, pantsC)
                    px(28f, 116f, 18f, 6f, 0xFF1B1E2B.toInt())
                    px(50f, 116f, 18f, 6f, 0xFF1B1E2B.toInt())
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = name.ifBlank { "Player" },
                    color = AccentGreen,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.widthIn(max = 96.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(16) },
                    label = { Text(stringResource(R.string.label_player_name)) },
                    placeholder = { Text(stringResource(R.string.hint_player_name)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrimaryViolet,
                        unfocusedBorderColor = Color(0xFF3A4058),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedContainerColor = PanelDarkDeep,
                        unfocusedContainerColor = PanelDarkDeep
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("player_name_input")
                )

                SwatchPicker(
                    label = stringResource(R.string.label_shirt_color),
                    selected = shirt,
                    colors = listOf("#3f7fd6", "#e04f5f", "#4fa860", "#f0b429", "#9b5de5", "#181c28"),
                    onPick = { shirt = it }
                )
                SwatchPicker(
                    label = stringResource(R.string.label_pants_color),
                    selected = pants,
                    colors = listOf("#2b3550", "#4a3728", "#1f6f50", "#5a5f73", "#14161f"),
                    onPick = { pants = it }
                )
                SwatchPicker(
                    label = stringResource(R.string.label_skin_tone),
                    selected = skin,
                    colors = listOf("#f3cfb6", "#e0b090", "#c68a60", "#8d5a3b", "#5c3824"),
                    onPick = { skin = it }
                )
                SwatchPicker(
                    label = stringResource(R.string.label_hair_color),
                    selected = hair,
                    colors = listOf("#2b1d14", "#6b4226", "#d9b85b", "#b83b3b", "#1f2433"),
                    onPick = { hair = it }
                )
            }
        }

        Spacer(Modifier.height(16.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("player_close_button")
            ) {
                Text(stringResource(R.string.action_close), color = Color.White)
            }
            GradientPrimaryButton(
                text = stringResource(R.string.action_save_look),
                onClick = { onSave(PlayerProfile(name, shirt, pants, skin, hair)) },
                testTag = "player_save_button",
                modifier = Modifier.weight(1.3f)
            )
        }
    }
}

@Composable
private fun SwatchPicker(
    label: String,
    selected: String,
    colors: List<String>,
    onPick: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            colors.forEach { hex ->
                val isSelected = selected.equals(hex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(30.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color(parseColorHex(hex)))
                        .border(
                            width = if (isSelected) 2.5.dp else 1.5.dp,
                            color = if (isSelected) Color.White else Color(0x44FFFFFF),
                            shape = RoundedCornerShape(6.dp)
                        )
                        .clickable { onPick(hex) }
                )
            }
        }
    }
}

@Composable
fun InviteFriendsModal(
    inviteUrl: String,
    friends: List<FriendSpec>,
    onAddFriend: (String) -> Unit,
    onToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var friendName by remember { mutableStateOf("") }

    fun copyLink() {
        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cb?.setPrimaryClip(ClipData.newPlainText("Mahesh World Invite", inviteUrl))
        onToast("Invite link copied!")
    }

    fun shareLink() {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Play Mahesh World with me!")
            putExtra(Intent.EXTRA_TEXT, "Join my Big City in Mahesh World!\n$inviteUrl")
        }
        context.startActivity(Intent.createChooser(intent, "Share Mahesh World invite"))
    }

    ModalCard(
        title = stringResource(R.string.invite_modal_title),
        subtitle = stringResource(R.string.invite_modal_subtitle),
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelDarkDeep, RoundedCornerShape(12.dp))
                .border(1.dp, PanelLine, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                stringResource(R.string.label_invite_link),
                color = TextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = inviteUrl,
                color = Color(0xFFD5DCF2),
                fontSize = 11.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0B0F1A), RoundedCornerShape(8.dp))
                    .padding(10.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = { copyLink() },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("copy_invite_button")
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.action_copy), color = Color.White)
                }
                GradientPrimaryButton(
                    text = stringResource(R.string.action_share_link),
                    icon = Icons.Rounded.Share,
                    onClick = { shareLink() },
                    testTag = "share_invite_button",
                    modifier = Modifier.weight(1.2f)
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(PanelDarkDeep, RoundedCornerShape(12.dp))
                .border(1.dp, PanelLine, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                stringResource(R.string.label_spawn_friend),
                color = TextMuted,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = friendName,
                    onValueChange = { friendName = it.take(16) },
                    placeholder = { Text(stringResource(R.string.hint_friend_name)) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AccentGreen,
                        unfocusedBorderColor = Color(0xFF3A4058),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedContainerColor = Color(0xFF0B0F1A),
                        unfocusedContainerColor = Color(0xFF0B0F1A)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("friend_name_input")
                )
                GradientPrimaryButton(
                    text = stringResource(R.string.action_add_friend),
                    brush = Brush.horizontalGradient(listOf(AccentGreenStart, AccentGreenEnd)),
                    textColor = AccentGreenDark,
                    onClick = {
                        onAddFriend(friendName)
                        friendName = ""
                    },
                    testTag = "add_friend_button"
                )
            }

            if (friends.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    friends.take(4).forEach { f ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier
                                .background(Color(0xFF23283D), RoundedCornerShape(16.dp))
                                .border(1.dp, Color(0xFF3D4566), RoundedCornerShape(16.dp))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .background(Color(parseColorHex(f.shirt)), RoundedCornerShape(3.dp))
                            )
                            Text(f.name, color = Color.White, fontSize = 11.sp, maxLines = 1)
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(14.dp))
        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("invite_close_button")
        ) {
            Text(stringResource(R.string.action_close), color = Color.White)
        }
    }
}

@Composable
fun RateAppModal(
    savedRating: SavedRating?,
    onSubmit: (Int, String) -> Unit,
    onDismiss: () -> Unit
) {
    var stars by remember(savedRating) { mutableIntStateOf(savedRating?.stars ?: 0) }
    var comment by remember(savedRating) { mutableStateOf(savedRating?.comment ?: "") }
    var feedbackNote by remember(savedRating) {
        mutableStateOf(
            if (savedRating != null) "Your last rating: ${savedRating.stars} of 5. You can change it."
            else ""
        )
    }

    ModalCard(
        title = stringResource(R.string.rate_modal_title),
        subtitle = stringResource(R.string.rate_modal_subtitle),
        onDismiss = onDismiss
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.fillMaxWidth()
        ) {
            for (i in 1..5) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .clickable { stars = i }
                        .testTag("rate_star_$i"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = "$i stars",
                        tint = if (i <= stars) StarYellow else Color(0xFF4A5068),
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = comment,
            onValueChange = { comment = it.take(400) },
            placeholder = { Text(stringResource(R.string.hint_rate_comment)) },
            minLines = 3,
            maxLines = 4,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = PrimaryViolet,
                unfocusedBorderColor = Color(0xFF3A4058),
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedContainerColor = PanelDarkDeep,
                unfocusedContainerColor = PanelDarkDeep
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("rate_comment_input")
        )

        if (feedbackNote.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text(feedbackNote, color = Color(0xFF9CE2B6), fontSize = 12.sp, textAlign = TextAlign.Center)
        }

        Spacer(Modifier.height(14.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("rate_close_button")
            ) {
                Text(stringResource(R.string.action_close), color = Color.White)
            }
            GradientPrimaryButton(
                text = stringResource(R.string.action_submit_rating),
                onClick = {
                    if (stars == 0) {
                        feedbackNote = "Please tap a star first."
                    } else {
                        onSubmit(stars, comment)
                        onDismiss()
                    }
                },
                testTag = "rate_submit_button",
                modifier = Modifier.weight(1.4f)
            )
        }
    }
}

@Composable
fun WorldMenuModal(
    state: GameUiState,
    onTeleportCity: () -> Unit,
    onOpenPlayer: () -> Unit,
    onSave: () -> Unit,
    onLoad: () -> Unit,
    onNewWorld: () -> Unit,
    onToggleNight: () -> Unit,
    onOpenRate: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalCard(
        title = stringResource(R.string.menu_title),
        subtitle = stringResource(R.string.menu_subtitle),
        onDismiss = onDismiss
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MenuRowButton(
                label = stringResource(R.string.action_city),
                icon = Icons.Rounded.LocationCity,
                onClick = onTeleportCity,
                testTag = "menu_city"
            )
            MenuRowButton(
                label = stringResource(R.string.action_player),
                icon = Icons.Rounded.Person,
                onClick = onOpenPlayer,
                testTag = "menu_player"
            )
            MenuRowButton(
                label = if (state.nightMode) stringResource(R.string.action_day) else stringResource(R.string.action_night),
                icon = if (state.nightMode) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                onClick = {
                    onToggleNight()
                    onDismiss()
                },
                testTag = "menu_day_night"
            )
            HorizontalDivider(color = PanelLine, modifier = Modifier.padding(vertical = 2.dp))
            MenuRowButton(
                label = stringResource(R.string.action_save),
                icon = Icons.Rounded.Save,
                onClick = {
                    onSave()
                    onDismiss()
                },
                testTag = "menu_save"
            )
            MenuRowButton(
                label = stringResource(R.string.action_load),
                icon = Icons.Rounded.FolderOpen,
                onClick = onLoad,
                testTag = "menu_load"
            )
            MenuRowButton(
                label = stringResource(R.string.action_new_world),
                icon = Icons.Rounded.Public,
                onClick = onNewWorld,
                testTag = "menu_new_world"
            )
            HorizontalDivider(color = PanelLine, modifier = Modifier.padding(vertical = 2.dp))
            MenuRowButton(
                label = stringResource(R.string.action_rate),
                icon = Icons.Rounded.Star,
                accent = StarYellow,
                onClick = onOpenRate,
                testTag = "menu_rate"
            )
        }

        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.privacy_note),
            color = TextMuted,
            fontSize = 11.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onDismiss,
            colors = ButtonDefaults.buttonColors(containerColor = PanelButton),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("menu_close_button")
        ) {
            Text(stringResource(R.string.action_close), color = Color.White)
        }
    }
}

@Composable
private fun MenuRowButton(
    label: String,
    icon: ImageVector,
    accent: Color = AccentGreen,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(PanelButton)
            .border(1.dp, Color(0xFF464B65), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        Text(label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
    }
}
