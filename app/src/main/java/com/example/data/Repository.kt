package com.example.data

import android.content.Context
import android.util.Log
import com.example.network.AiClient
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.withContext

class Repository(context: Context) {
    private val db = AppDatabase.getDatabase(context)
    private val agentDao = db.agentDao()
    private val messageDao = db.messageDao()
    private val skillRoadmapDao = db.skillRoadmapDao()
    private val profileDao = db.userProfileDao()
    private val settingsDao = db.appSettingsDao()

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    // --- Selectors & Flows ---
    val allAgents: Flow<List<AgentEntity>> = agentDao.getAllAgents()
    val roadmaps: Flow<List<SkillRoadmapEntity>> = skillRoadmapDao.getAllRoadmaps()
    val userProfile: Flow<UserProfileEntity?> = profileDao.getProfile()
    val appSettings: Flow<AppSettingsEntity?> = settingsDao.getSettings()

    fun getMessagesForAgent(agentId: String): Flow<List<MessageEntity>> {
        return messageDao.getMessagesForAgent(agentId)
    }

    // --- Profile & Settings ops ---
    suspend fun saveProfile(profile: UserProfileEntity) {
        profileDao.insertProfile(profile)
    }

    suspend fun saveSettings(settings: AppSettingsEntity) = withContext(Dispatchers.IO) {
        settingsDao.insertSettings(settings)
    }

    // --- Agent ops ---
    suspend fun createCustomAgent(agent: AgentEntity) {
        agentDao.insertAgent(agent)
    }

    suspend fun deleteCustomAgent(id: String) {
        agentDao.deleteAgentById(id)
    }

    // --- Message handling ---
    suspend fun saveMessage(agentId: String, sender: String, text: String) {
        messageDao.insertMessage(
            MessageEntity(
                agentId = agentId,
                sender = sender,
                text = text,
                timestamp = System.currentTimeMillis()
            )
        )
    }

    suspend fun clearChatHistory(agentId: String) {
        messageDao.clearMessagesForAgent(agentId)
    }

    suspend fun clearAllChats() = withContext(Dispatchers.IO) {
        messageDao.clearAllMessages()
    }

    /**
     * Executes the conversational logic with the chosen AI agent & active engine settings
     */
    suspend fun generateAiResponse(agentId: String, userPrompt: String): String = withContext(Dispatchers.IO) {
        // 1. Log user message first
        saveMessage(agentId, "user", userPrompt)

        // 2. Fetch active settings and agent
        val settings = settingsDao.getSettingsSync() ?: AppSettingsEntity()
        val agents = agentDao.getAllAgents().firstOrNull() ?: emptyList()
        val activeAgent = agents.find { it.id == agentId } ?: return@withContext "Error: Agent not found."

        // Update profile general chat statistics dynamically!
        incrementProfileChats()

        // 3. Fetch recent message history to provide chat context (last 15 messages)
        val historyEntities = messageDao.getMessagesForAgentSync(agentId)
        // Convert historyEntities to Pair of (sender, text) - excluding the very last message we just saved
        val historyPairs = historyEntities
            .dropLast(1) // exclude recent userPrompt
            .takeLast(14)
            .map { it.sender to it.text }

        val systemPrompt = buildSystemPrompt(activeAgent, settings.detailLevel)

        // 4. Query selected engine
        val replyStr = when (settings.activeEngine) {
            "gemini_flash" -> {
                Log.d("Repository", "Calling AI: Gemini default")
                AiClient.callGemini(
                    apiKey = "", // Uses template default from BuildConfig
                    prompt = userPrompt,
                    systemInstruction = systemPrompt,
                    history = historyPairs,
                    temperature = settings.temperature,
                    modelName = "gemini-3.5-flash"
                )
            }
            "custom_gemini" -> {
                Log.d("Repository", "Calling AI: Gemini custom")
                AiClient.callGemini(
                    apiKey = settings.customGeminiKey,
                    prompt = userPrompt,
                    systemInstruction = systemPrompt,
                    history = historyPairs,
                    temperature = settings.temperature,
                    modelName = "gemini-3.5-flash"
                )
            }
            "custom_openai" -> {
                Log.d("Repository", "Calling AI: OpenAI custom")
                AiClient.callOpenAi(
                    apiKey = settings.customOpenAiKey,
                    prompt = userPrompt,
                    systemInstruction = systemPrompt,
                    history = historyPairs,
                    temperature = settings.temperature,
                    modelName = "gpt-4o-mini"
                )
            }
            else -> "Error: Unknown AI Engine specified."
        }

        // 5. Store and return Response
        saveMessage(agentId, "agent", replyStr)
        replyStr
    }

    private fun buildSystemPrompt(agent: AgentEntity, detailLevel: String): String {
        val basePrompt = """
            ${agent.systemInstruction}
            
            Format Instructions:
            - Respond as a premier conversational AI assistant with expertise in ${agent.role}.
            - Help the user learn and develop their skills iteratively, offering specific action items, exercises, or feedback.
            - Feel free to format your answers elegantly using bolding and clear lists.
            - When answering questions, be mindful of the requested style: $detailLevel details.
        """.trimIndent()

        val styleModifier = when (detailLevel) {
            "concise" -> "Keep your responses ultra-concise, direct, and under 3-4 bullet points. Focus purely on immediate takeaways."
            "elaborate" -> "Provide exhaustive answers, detailed breakdowns, conceptual background, and step-by-step learning structures."
            else -> "Provide a balanced, highly structured, and engaging response with clear next steps."
        }

        return "$basePrompt\n$styleModifier"
    }

    private suspend fun incrementProfileChats() {
        val currentProfile = profileDao.getProfileSync() ?: UserProfileEntity()
        profileDao.insertProfile(
            currentProfile.copy(totalChats = currentProfile.totalChats + 1)
        )
    }

    // --- Roadmap Skill Ops ---
    suspend fun updateSkillRoadmap(roadmap: SkillRoadmapEntity) {
        skillRoadmapDao.updateRoadmap(roadmap)
    }

    // --- Database Population on first-launch ---
    suspend fun prepopulateDatabaseIfNeeded() = withContext(Dispatchers.IO) {
        val existingAgents = agentDao.getAllAgents().firstOrNull() ?: emptyList()
        if (existingAgents.isNotEmpty()) {
            return@withContext // Database already seeded!
        }

        Log.d("Repository", "DB is empty. Seeding initial learning data...")

        // 1. Default settings
        settingsDao.insertSettings(AppSettingsEntity())

        // 2. Default learner profile
        profileDao.insertProfile(UserProfileEntity())

        // 3. Default AI Learning Agents
        val defaultAgents = listOf(
            AgentEntity(
                id = "code_architect",
                name = "Code Architect",
                role = "Programming & Tech Coach",
                description = "Master Kotlin, Jetpack Compose, state management, and robust mobile architecture guides.",
                systemInstruction = "You are the 'Code Architect', a premium tech mentor specializing in Android Development, Kotlin, Jetpack Compose, Clean Architecture, and Room database patterns. Explain technical concepts with clean code examples, teach programming principles, and review code structures with elegant instructions.",
                iconName = "code",
                isCustom = false
            ),
            AgentEntity(
                id = "language_coach",
                name = "Language Mentor",
                role = "Conversational & Grammar Coach",
                description = "Practice foreign languages, check written grammar, and prepare for interviews.",
                systemInstruction = "You are the 'Language Mentor', a supportive linguistic coach. Practice dialogs, assess grammar, offer translations with friendly suggestions, explain grammar rules simply, and suggest vocabulary exercises to develop fluency.",
                iconName = "language",
                isCustom = false
            ),
            AgentEntity(
                id = "product_strategist",
                name = "Product Strategist",
                role = "Business & Leadership Mentor",
                description = "Prepare pitch concepts, solve business frameworks, and structure product launches.",
                systemInstruction = "You are the 'Product Strategist', an expert business adviser for startups, strategy frameworks, pitch decks, and leadership. Guide the user through business modeling canvases, copywriting hooks, and building growth metrics.",
                iconName = "business",
                isCustom = false
            ),
            AgentEntity(
                id = "creative_companion",
                name = "Creative Companion",
                role = "Art & Design Critic",
                description = "Brainstorm beautiful layouts, master Material 3 principles, and polish creative pieces.",
                systemInstruction = "You are the 'Creative Companion', a visual art and UI design critic. Guide the user in color theory, typography, negative space, spacing systems, responsive design, and creative layouts.",
                iconName = "palette",
                isCustom = false
            ),
            AgentEntity(
                id = "academic_tutor",
                name = "Academic Tutor",
                role = "General Sciences Specialist",
                description = "Break complex scientific papers, physics problems, and calculus formulas.",
                systemInstruction = "You are the 'Academic Tutor', a patient and expert academic instructor. Break down complex math equations, scientific theories, physics problems, or historical events with step-by-step proofs and analogies.",
                iconName = "school",
                isCustom = false
            )
        )
        for (agent in defaultAgents) {
            agentDao.insertAgent(agent)
        }

        // 4. Default Skill Roadmaps
        val initialRoadmaps = listOf(
            SkillRoadmapEntity(
                id = "roadmap_compose",
                name = "Kotlin & Jetpack Compose",
                category = "Mobile Engineering",
                description = "Master modern Android UI construction with insets, beautiful animations, and local Room databases.",
                progressPercent = 40,
                milestonesJson = serializeMilestones(
                    listOf(
                        Milestone("Understand Composable Functions & Recomposition", true),
                        Milestone("Master Remember and StateFlow State Hoisting", true),
                        Milestone("Implement Edge-to-Edge and Scaffold Safe Insets", false),
                        Milestone("Configure Local Room SQLite Database Tables", false),
                        Milestone("Create Canvas Visual Graphs and Dynamic Animations", false)
                    )
                ),
                activeCompanionId = "code_architect"
            ),
            SkillRoadmapEntity(
                id = "roadmap_public_speaking",
                name = "Public Speaking & Storytelling",
                category = "Leadership & Sales",
                description = "Conquer speech anxiety, structure elegant pitches, and command presence.",
                progressPercent = 20,
                milestonesJson = serializeMilestones(
                    listOf(
                        Milestone("Create hook sentences utilizing emotional storytelling", true),
                        Milestone("Practice speech pauses, cadence, and visual eye-contact", false),
                        Milestone("Formulate concise answers under high stress (Q&A prep)", false),
                        Milestone("Deconstruct slides for maximum visual focus (M3 slide cards)", false)
                    )
                ),
                activeCompanionId = "product_strategist"
            ),
            SkillRoadmapEntity(
                id = "roadmap_ui_design",
                name = "User Interface Design",
                category = "Creative & Fine Arts",
                description = "Master visual hierarchy, accessibility, and high contrast typography alignment.",
                progressPercent = 50,
                milestonesJson = serializeMilestones(
                    listOf(
                        Milestone("Verify high color contrast for clear accessibility", true),
                        Milestone("Align interactive elements with 48dp touch targets", true),
                        Milestone("Implement clear structural padding and spacing grids", false),
                        Milestone("Define responsive layouts utilizing dynamic viewport classes", false)
                    )
                ),
                activeCompanionId = "creative_companion"
            ),
            SkillRoadmapEntity(
                id = "roadmap_marketing",
                name = "Conversion Copywriting",
                category = "Business & Strategy",
                description = "Write landing page titles that hook attention and double click-through metrics.",
                progressPercent = 0,
                milestonesJson = serializeMilestones(
                    listOf(
                        Milestone("Identify primary audience desires & core objections", false),
                        Milestone("Structure a strong high-converting header hook (AIDA)", false),
                        Milestone("Draft micro-copy button scripts that drive click-throughs", false),
                        Milestone("Review landing page feedback with conversion guides", false)
                    )
                ),
                activeCompanionId = "product_strategist"
            )
        )

        skillRoadmapDao.insertRoadmaps(initialRoadmaps)
    }

    // --- Parser Helpers ---
    private fun serializeMilestones(milestones: List<Milestone>): String {
        val type = Types.newParameterizedType(List::class.java, Milestone::class.java)
        val adapter = moshi.adapter<List<Milestone>>(type)
        return adapter.toJson(milestones)
    }

    fun deserializeMilestones(json: String): List<Milestone> {
        return try {
            val type = Types.newParameterizedType(List::class.java, Milestone::class.java)
            val adapter = moshi.adapter<List<Milestone>>(type)
            adapter.fromJson(json) ?: emptyList()
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun serializeMilestonesToString(milestones: List<Milestone>): String {
        return serializeMilestones(milestones)
    }
}

data class Milestone(
    val title: String,
    val isCompleted: Boolean = false
)
