package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "ai_agents")
data class AgentEntity(
    @PrimaryKey val id: String,
    val name: String,
    val role: String,
    val description: String,
    val systemInstruction: String,
    val iconName: String, // e.g. "code", "language", "business", "palette", "school", "face"
    val isCustom: Boolean = false,
    val createdTime: Long = System.currentTimeMillis()
)

@Entity(tableName = "chat_messages")
data class MessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val agentId: String,
    val sender: String, // "user", "agent"
    val text: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "skill_roadmaps")
data class SkillRoadmapEntity(
    @PrimaryKey val id: String,
    val name: String,
    val category: String,
    val description: String,
    val progressPercent: Int = 0, // 0 to 100
    val milestonesJson: String, // A JSON string containing milestone milestones
    val activeCompanionId: String = "code_architect"
)

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: String = "default_user",
    val name: String = "Aspiring Learner",
    val bio: String = "Passionate about learning advanced techniques and masteries through AI companions.",
    val focusArea: String = "Android & Product Design",
    val currentStreak: Int = 3,
    val completedRoadmapsCount: Int = 1,
    val totalChats: Int = 12,
    val avatarName: String = "avatar_leo" // avatar reference
)

@Entity(tableName = "app_settings")
data class AppSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val activeEngine: String = "gemini_flash", // "gemini_flash", "custom_gemini", "custom_openai"
    val customGeminiKey: String = "",
    val customOpenAiKey: String = "",
    val temperature: Float = 0.7f,
    val detailLevel: String = "balanced" // "concise", "balanced", "elaborate"
)
