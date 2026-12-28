package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SavedRating
import com.example.data.SavedWorldData
import com.example.data.WorldStorage
import com.example.game.EngineListener
import com.example.game.FriendSpec
import com.example.game.HOTBAR_ITEMS
import com.example.game.InviteLinkHelper
import com.example.game.PlayerProfile
import com.example.game.TextureAtlas
import com.example.game.VoxelEngine
import com.example.game.WorldConst
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

enum class ActiveModal {
    NONE, PLAYER, INVITE, RATE, MENU
}

data class GameUiState(
    val showSplash: Boolean = true,
    val selectedSlot: Int = 4, // Grass default
    val crystalsFound: Int = 0,
    val crystalsTotal: Int = 24,
    val crystalPopToken: Int = 0,
    val nightMode: Boolean = false,
    val flyMode: Boolean = false,
    val profile: PlayerProfile = PlayerProfile(),
    val friends: List<FriendSpec> = emptyList(),
    val currentSeed: Int = WorldConst.DEFAULT_SEED,
    val activeModal: ActiveModal = ActiveModal.NONE,
    val toastMessage: String? = null,
    val toastToken: Int = 0,
    val savedRating: SavedRating? = null,
    val hasSavedWorld: Boolean = false
)

class GameViewModel(application: Application) : AndroidViewModel(application), EngineListener {

    private val storage = WorldStorage(application)
    val atlasBundle: TextureAtlas.AtlasBundle = TextureAtlas.build()

    val blockIconBitmaps: Map<Byte, ImageBitmap> =
        atlasBundle.blockIcons.mapValues { it.value.asImageBitmap() }
    val axeIconBitmaps: Map<String, ImageBitmap> =
        atlasBundle.axeIcons.mapValues { it.value.asImageBitmap() }
    val splashLogoBitmaps: List<ImageBitmap> = listOfNotNull(
        atlasBundle.blockIcons[WorldConst.WALL]?.asImageBitmap(),
        atlasBundle.blockIcons[WorldConst.DIAMOND]?.asImageBitmap(),
        atlasBundle.blockIcons[WorldConst.LAMP]?.asImageBitmap()
    )

    private val _uiState = MutableStateFlow(
        GameUiState(
            profile = storage.loadProfile(),
            savedRating = storage.loadRating(),
            hasSavedWorld = storage.hasSavedWorld(),
            currentSeed = WorldConst.DEFAULT_SEED
        )
    )
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private var toastJob: Job? = null

    val engine: VoxelEngine = VoxelEngine(this)

    init {
        engine.selectedSlot = 4
        _uiState.update { it.copy(currentSeed = engine.world.currentSeed) }
        viewModelScope.launch {
            delay(2300)
            dismissSplash()
        }
    }

    fun dismissSplash() {
        if (_uiState.value.showSplash) {
            _uiState.update { it.copy(showSplash = false) }
            engine.activeInput = true
        }
    }

    fun selectSlot(index: Int) {
        val wrapped = ((index % HOTBAR_ITEMS.size) + HOTBAR_ITEMS.size) % HOTBAR_ITEMS.size
        engine.selectedSlot = wrapped
        _uiState.update { it.copy(selectedSlot = wrapped) }
    }

    fun teleportToCity() {
        engine.requestTeleportCity()
        closeModal()
    }

    fun toggleNight() {
        engine.requestToggleNight()
    }

    fun toggleFly() {
        engine.requestToggleFly()
    }

    fun newWorld() {
        val seed = Random.nextInt(1, 1_000_000_000)
        engine.requestNewWorld(seed)
        _uiState.update { it.copy(currentSeed = seed, activeModal = ActiveModal.NONE) }
        engine.activeInput = !_uiState.value.showSplash
    }

    fun saveWorld() {
        val snap = engine.captureSnapshot()
        val profile = _uiState.value.profile
        viewModelScope.launch(Dispatchers.IO) {
            val ok = storage.saveWorld(
                SavedWorldData(
                    blocks = snap.blocks,
                    seed = snap.seed,
                    px = snap.px,
                    py = snap.py,
                    pz = snap.pz,
                    yaw = snap.yaw,
                    pitch = snap.pitch,
                    profile = profile
                )
            )
            _uiState.update { it.copy(hasSavedWorld = ok || it.hasSavedWorld) }
            showToast(if (ok) "World & player saved on this device" else "Could not save world")
        }
    }

    fun loadWorld() {
        viewModelScope.launch(Dispatchers.IO) {
            val data = storage.loadWorld()
            if (data == null) {
                showToast("No saved world yet")
                return@launch
            }
            engine.requestLoadSnapshot(
                blocks = data.blocks,
                seed = data.seed,
                px = data.px,
                py = data.py,
                pz = data.pz,
                yaw = data.yaw,
                pitch = data.pitch
            )
            _uiState.update {
                it.copy(
                    profile = data.profile,
                    currentSeed = data.seed,
                    activeModal = ActiveModal.NONE
                )
            }
            engine.activeInput = !_uiState.value.showSplash
        }
    }

    fun openModal(modal: ActiveModal) {
        engine.activeInput = false
        _uiState.update { it.copy(activeModal = modal) }
    }

    fun closeModal() {
        _uiState.update { it.copy(activeModal = ActiveModal.NONE) }
        if (!_uiState.value.showSplash) {
            engine.activeInput = true
        }
    }

    fun saveProfile(profile: PlayerProfile) {
        val clean = profile.copy(name = profile.name.trim().ifBlank { "Player" }.take(16))
        storage.saveProfile(clean)
        _uiState.update { it.copy(profile = clean, activeModal = ActiveModal.NONE) }
        if (!_uiState.value.showSplash) engine.activeInput = true
        showToast("Saved look for ${clean.name}!")
    }

    fun inviteUrl(): String = InviteLinkHelper.buildInviteUrl(_uiState.value.currentSeed, _uiState.value.profile)

    fun addRandomFriend(rawName: String) {
        val currentCount = _uiState.value.friends.size
        val fname = rawName.trim().ifBlank { "Friend ${currentCount + 1}" }.take(16)
        val shirts = listOf("#e04f5f", "#4fa860", "#f0b429", "#9b5de5", "#3f7fd6", "#22c8a3")
        val skins = listOf("#f3cfb6", "#e0b090", "#c68a60", "#8d5a3b")
        val hairs = listOf("#2b1d14", "#6b4226", "#d9b85b", "#1f2433")
        val spec = FriendSpec(
            id = System.nanoTime(),
            name = fname,
            shirt = shirts.random(),
            pants = "#2b3550",
            skin = skins.random(),
            hair = hairs.random()
        )
        engine.requestSpawnFriend(spec)
        showToast("$fname joined your Big City!")
    }

    fun handleDeepLink(uri: Uri?) {
        val payload = InviteLinkHelper.parseInviteUri(uri) ?: return
        engine.requestNewWorld(payload.seed)
        _uiState.update { it.copy(currentSeed = payload.seed) }
        payload.host?.let { host ->
            engine.requestSpawnFriend(host)
            showToast("Joined ${host.name}'s Big City!")
        } ?: showToast("Loaded invited Big City world!")
    }

    fun submitRating(stars: Int, comment: String) {
        val saved = storage.saveRating(stars, comment)
        _uiState.update { it.copy(savedRating = saved) }
        showToast("Thank you! You rated $stars of 5")
    }

    fun setStick(x: Float, y: Float) {
        engine.moveStickX = x
        engine.moveStickY = y
    }

    fun setJumpHeld(held: Boolean) {
        engine.jumpHeld = held
    }

    fun doBreak() = engine.requestBreak()
    fun doPlace() = engine.requestPlace()
    fun addLookDelta(dx: Float, dy: Float) = engine.addLookDelta(dx, dy)

    fun showToast(message: String) {
        _uiState.update { it.copy(toastMessage = message, toastToken = it.toastToken + 1) }
        toastJob?.cancel()
        toastJob = viewModelScope.launch {
            delay(2000)
            _uiState.update { it.copy(toastMessage = null) }
        }
    }

    override fun onToast(message: String) {
        showToast(message)
    }

    override fun onCrystalsChanged(found: Int, total: Int, popped: Boolean) {
        _uiState.update {
            it.copy(
                crystalsFound = found,
                crystalsTotal = total,
                crystalPopToken = if (popped) it.crystalPopToken + 1 else it.crystalPopToken
            )
        }
    }

    override fun onFlyChanged(flying: Boolean) {
        _uiState.update { it.copy(flyMode = flying) }
    }

    override fun onNightChanged(night: Boolean) {
        _uiState.update { it.copy(nightMode = night) }
    }

    override fun onFriendsChanged(friends: List<FriendSpec>) {
        _uiState.update { it.copy(friends = friends) }
    }
}
