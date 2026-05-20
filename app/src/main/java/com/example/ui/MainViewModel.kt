package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class MainViewModel(context: Context) : ViewModel() {
    private val repository = Repository(context)

    // --- Screen Router State ---
    val currentScreen = MutableStateFlow("explore") // "explore", "skills", "profile", "settings", "chat"
    val activeChatAgentId = MutableStateFlow<String?>(null)

    // --- App Flows ---
    val agentsState: StateFlow<List<AgentEntity>> = repository.allAgents
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val roadmapsState: StateFlow<List<SkillRoadmapEntity>> = repository.roadmaps
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val profileState: StateFlow<UserProfileEntity?> = repository.userProfile
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val settingsState: StateFlow<AppSettingsEntity?> = repository.appSettings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // AI thinking indicator
    val isGenerating = MutableStateFlow(false)

    // Active agent details state
    val activeAgent = activeChatAgentId.flatMapLatest { id ->
        agentsState.map { list -> list.find { it.id == id } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // Reactive chat messages for currently active chat session
    @OptIn(ExperimentalCoroutinesApi::class)
    val activeChatMessages: StateFlow<List<MessageEntity>> = activeChatAgentId.flatMapLatest { id ->
        if (id != null) {
            repository.getMessagesForAgent(id)
        } else {
            flowOf(emptyList())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        // Pre-populate database with learning content on first launch
        viewModelScope.launch {
            repository.prepopulateDatabaseIfNeeded()
        }
    }

    // --- Router Controls ---
    fun navigateTo(screen: String, agentId: String? = null) {
        currentScreen.value = screen
        activeChatAgentId.value = agentId
    }

    // --- AI Chat Actions ---
    fun sendMessage(text: String) {
        val agentId = activeChatAgentId.value ?: return
        if (text.isBlank()) return

        viewModelScope.launch {
            try {
                isGenerating.value = true
                repository.generateAiResponse(agentId, text)
            } catch (e: Exception) {
                // Log and recover
                repository.saveMessage(agentId, "agent", "Sorry, an unexpected error occurred while communicating with the model: ${e.message}")
            } finally {
                isGenerating.value = false
            }
        }
    }

    fun clearActiveChatHistory() {
        val agentId = activeChatAgentId.value ?: return
        viewModelScope.launch {
            repository.clearChatHistory(agentId)
        }
    }

    fun clearAllConversations() {
        viewModelScope.launch {
            repository.clearAllChats()
        }
    }

    // --- Profile Actions ---
    fun updateUserProfile(name: String, bio: String, focus: String, avatar: String) {
        viewModelScope.launch {
            val updated = (profileState.value ?: UserProfileEntity()).copy(
                name = name.ifBlank { "Learner" },
                bio = bio,
                focusArea = focus,
                avatarName = avatar
            )
            repository.saveProfile(updated)
        }
    }

    // --- Settings Actions ---
    fun updateSettings(engine: String, geminiKey: String, openAiKey: String, temp: Float, detail: String) {
        viewModelScope.launch {
            val updated = AppSettingsEntity(
                activeEngine = engine,
                customGeminiKey = geminiKey,
                customOpenAiKey = openAiKey,
                temperature = temp,
                detailLevel = detail
            )
            repository.saveSettings(updated)
        }
    }

    // --- Custom Agent Actions ---
    fun addNewAgent(name: String, role: String, description: String, instructions: String, icon: String) {
        viewModelScope.launch {
            val id = "custom_agent_" + System.currentTimeMillis()
            val newAgent = AgentEntity(
                id = id,
                name = name,
                role = role,
                description = description,
                systemInstruction = instructions,
                iconName = icon,
                isCustom = true
            )
            repository.createCustomAgent(newAgent)
        }
    }

    fun removeAgent(agentId: String) {
        viewModelScope.launch {
            repository.deleteCustomAgent(agentId)
            // If deleting the active chat agent, go back to explore screen
            if (activeChatAgentId.value == agentId) {
                navigateTo("explore")
            }
        }
    }

    // --- Interactive Roadmap Actions ---
    fun toggleMilestone(roadmapId: String, milestoneTitle: String) {
        viewModelScope.launch {
            val list = roadmapsState.value
            val target = list.find { it.id == roadmapId } ?: return@launch

            val milestones = repository.deserializeMilestones(target.milestonesJson).toMutableList()
            val index = milestones.indexOfFirst { it.title == milestoneTitle }
            if (index != -1) {
                val old = milestones[index]
                milestones[index] = old.copy(isCompleted = !old.isCompleted)
            }

            // Calculate progress percent
            val total = milestones.size
            val completed = milestones.count { it.isCompleted }
            val percent = if (total > 0) (completed * 100) / total else 0

            val updated = target.copy(
                progressPercent = percent,
                milestonesJson = repository.serializeMilestonesToString(milestones)
            )

            repository.updateSkillRoadmap(updated)
            
            // Increment streak or progress details when completing milestones!
            if (percent == 100) {
                incrementCompletedProfileCount()
            }
        }
    }

    private suspend fun incrementCompletedProfileCount() {
        val current = profileState.value ?: UserProfileEntity()
        repository.saveProfile(
            current.copy(
                completedRoadmapsCount = current.completedRoadmapsCount + 1,
                currentStreak = current.currentStreak + 1
            )
        )
    }
}

class MainViewModelFactory(private val context: Context) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return MainViewModel(context) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
