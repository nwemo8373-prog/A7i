package com.example.manager

import com.example.data.ConversationRepository
import com.example.model.ConversationMessage

class MemoryManager(private val repository: ConversationRepository) {

    @Volatile
    var lastOpenedApp: String = ""
        private set

    @Volatile
    var lastIntentSummary: String = ""
        private set

    fun noteActionExecuted(summary: String) {
        lastIntentSummary = summary
        if (summary.startsWith("فتح ")) {
            lastOpenedApp = summary.removePrefix("فتح ").trim()
        }
    }

    suspend fun getContextWindow(limit: Int = 12): List<ConversationMessage> {
        return repository.getRecentMessages(limit)
    }

    suspend fun recordTurn(
        role: String,
        content: String,
        intentType: String = "",
        engineUsed: String = "",
        actionStatus: String = "",
    ) {
        repository.addMessage(
            ConversationMessage(
                role = role,
                content = content,
                intentType = intentType,
                engineUsed = engineUsed,
                actionStatus = actionStatus,
            ),
        )
    }
}
