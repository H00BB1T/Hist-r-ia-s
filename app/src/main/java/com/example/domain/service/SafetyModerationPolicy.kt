package com.example.domain.service

data class SafetyCheckResult(
    val allowed: Boolean,
    val reason: String? = null
)

object SafetyModerationPolicy {
    private val piiEmailRegex = Regex("[a-zA-Z0-9._%+-]+@[a-zA-Z0-9.-]+\\.[a-zA-Z]{2,}")
    private val piiPhoneRegex = Regex("(?:\\+?55\\s?)?(?:\\(?\\d{2}\\)?\\s?)?9?\\d{4}[-.\\s]?\\d{4}")
    private val piiCpfRegex = Regex("\\b\\d{3}\\.?\\d{3}\\.?\\d{3}-?\\d{2}\\b")
    private val addressTerms = listOf(
        "rua ", "avenida ", "av. ", "cep ", "telefone", "whatsapp", "meu endereço",
        "moro na ", "minha escola fica", "número de celular", "cpf", "rg "
    )

    private val blockedSafetyTerms = listOf(
        "sangue", "assassinato", "matar", "arma de fogo", "suicídio", "automutilação",
        "violência extrema", "pornografia", "sexo", "nudez", "drogas ilícitas",
        "ódio racial", "tortura", "terrorismo", "abuso"
    )

    fun validateUserPrompt(prompt: String, characterNames: String = ""): SafetyCheckResult {
        val combined = "$prompt $characterNames".trim()
        if (combined.isBlank()) {
            return SafetyCheckResult(false, "Descreva uma ideia para a história antes de gerar.")
        }
        val lower = combined.lowercase()

        if (piiEmailRegex.containsMatchIn(combined) ||
            piiPhoneRegex.containsMatchIn(combined) ||
            piiCpfRegex.containsMatchIn(combined) ||
            addressTerms.any { it in lower }
        ) {
            return SafetyCheckResult(
                allowed = false,
                reason = "Para proteger a privacidade das crianças (LGPD), não inclua endereços, telefones, e-mails ou documentos no pedido."
            )
        }

        if (blockedSafetyTerms.any { it in lower }) {
            return SafetyCheckResult(
                allowed = false,
                reason = "Este tema não é adequado para histórias infantis. Tente uma aventura positiva, educativa ou mágica."
            )
        }

        return SafetyCheckResult(allowed = true)
    }

    fun validateForCommunityPublish(title: String, summary: String, chapters: List<String>): SafetyCheckResult {
        val fullText = buildString {
            append(title).append(' ')
            append(summary).append(' ')
            chapters.forEach { append(it).append(' ') }
        }
        val lower = fullText.lowercase()
        if (piiEmailRegex.containsMatchIn(fullText) ||
            piiPhoneRegex.containsMatchIn(fullText) ||
            piiCpfRegex.containsMatchIn(fullText)
        ) {
            return SafetyCheckResult(
                allowed = false,
                reason = "Publicação bloqueada: contém possíveis dados pessoais."
            )
        }
        if (blockedSafetyTerms.any { it in lower }) {
            return SafetyCheckResult(
                allowed = false,
                reason = "Publicação enviada para revisão por conter termos sensíveis."
            )
        }
        return SafetyCheckResult(allowed = true)
    }
}
