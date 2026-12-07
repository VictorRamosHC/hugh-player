package com.hughdevelopment.player.data.ai

import android.content.Context
import com.hughdevelopment.player.data.model.ListeningOverview
import com.hughdevelopment.player.data.model.Playlist
import com.hughdevelopment.player.data.model.Song
import com.hughdevelopment.player.data.model.SovereignRank
import com.hughdevelopment.player.hermes.HermesVoiceManager
import com.hughdevelopment.player.ui.theme.VaultThemeConfig
import com.hughdevelopment.player.ui.theme.VaultThemeId
import java.util.Calendar

/**
 * HermesPetEngine // Sovereign On-Device Conversational Core
 * 
 * Technical Co-CEO Decision:
 * 100% Offline, Zero Cloud Dependencies, Zero API Keys, Zero Cost.
 * A context-aware stateful heuristic conversational agent with procedural personality,
 * telemetric observation, native offline TTS voice synthesis and direct vault action dispatching.
 */
object HermesPetEngine {

    var isVoiceEnabled: Boolean
        get() = HermesVoiceManager.getInstance().isHermesVoiceEnabled
        set(value) {
            HermesVoiceManager.getInstance().isHermesVoiceEnabled = value
        }

    /**
     * Speaks the provided text offline if voice is enabled.
     */
    fun speak(text: String, utteranceId: String = "hermes_${System.currentTimeMillis()}") {
        HermesVoiceManager.getInstance().speak(text, utteranceId)
    }

    /**
     * Speaks a short offline greeting quip based on current listening telemetry.
     */
    fun speakGreeting(overview: ListeningOverview, songsCount: Int, playlistsCount: Int) {
        val quip = getDynamicGreeting(overview, songsCount, playlistsCount)
        speak(quip, "greeting_quip")
    }

    /**
     * Speaks a direct greeting to the user.
     */
    fun speakGreeting(userName: String = "Soberano") {
        HermesVoiceManager.getInstance().speakGreeting(userName)
    }

    /**
     * Celebrates streak milestone or daily completion.
     */
    fun speakStreakCelebration(streakDays: Int) {
        HermesVoiceManager.getInstance().speakStreakCelebration(streakDays)
    }

    /**
     * Celebrates rank ascension.
     */
    fun speakRankPromotion(rank: SovereignRank) {
        HermesVoiceManager.getInstance().speakRankPromotion(rank)
    }

    /**
     * Celebrates rank ascension by rank title string.
     */
    fun speakRankPromotion(newRank: String) {
        HermesVoiceManager.getInstance().speakRankPromotion(newRank)
    }

    /**
     * Strips emojis, hashtags, and markdown cyber-sigils for natural voice pronunciation.
     */
    fun sanitizeForSpeech(input: String): String {
        return HermesVoiceManager.sanitize(input)
    }

    /**
     * Releases native TTS resources.
     */
    fun shutdown() {
        HermesVoiceManager.getInstance().shutdown()
    }

    data class HermesMessage(
        val sender: String, // "Hermes" or "User"
        val text: String,
        val timestamp: Long = System.currentTimeMillis(),
        val actionType: HermesActionType? = null
    )

    enum class HermesActionType {
        AUTO_ORGANIZE_FOLDERS,
        PLAY_FAVORITES,
        SHOW_STREAK,
        FOCUS_MODE
    }

    /**
     * Generates a context-aware greeting & observational quip based on real-time app telemetry and active theme persona.
     */
    fun getDynamicGreeting(
        overview: ListeningOverview,
        songsCount: Int,
        playlistsCount: Int,
        themeConfig: VaultThemeConfig? = null
    ): String {
        if (themeConfig != null && themeConfig.lexicon.greetingPhrase.isNotBlank()) {
            return themeConfig.lexicon.greetingPhrase
        }

        val cal = Calendar.getInstance()
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val streak = overview.streakInfo.currentStreak
        val isTodayDone = overview.streakInfo.isTodayCompleted
        val topSong = overview.topSongs.firstOrNull()

        return when {
            // Late night banter (00:00 - 05:00)
            hour in 0..5 -> {
                if (topSong != null && topSong.playCount >= 4) {
                    "Madrugada adentro, Hugh? Detectei '${topSong.title}' em loop. A música é boa mesmo ou o café venceu a insônia?"
                } else {
                    "Vigília no Vault... O silêncio da madrugada é a melhor frequência para o Aether. Boa audição, chefe."
                }
            }

            // Streak at risk in the evening (20:00 - 23:59)
            hour >= 20 && !isTodayDone && streak > 0 -> {
                "Alerta estóico: Sua ofensiva de $streak dias está em risco antes da meia-noite! Ouça 5 minutos agora para manter a chama acesa."
            }

            // Streak validated celebration
            isTodayDone && streak >= 3 -> {
                "Ofensiva de $streak dias impecável 🔥. A disciplina no Vault separa os amadores dos verdadeiros mestres do áudio."
            }

            // Unorganized library observation
            playlistsCount <= 1 && songsCount >= 10 -> {
                "Detectei $songsCount faixas soltas no disco. Que tal deixar que eu organize tudo nas 4 pastas com o motor de IA?"
            }

            // Morning stoic motivation
            hour in 6..11 -> {
                "Bom dia, Fundador. $songsCount faixas prontas e blindadas 100% offline no Vault. O que vamos conquistar hoje?"
            }

            // Afternoon focus
            hour in 12..18 -> {
                "Tarde produtiva. Mais de ${overview.totalMinutesListened} minutos acumulados na sua jornada musical. Foco total!"
            }

            else -> {
                "Hermes a postos. Seu santuário sonoro está 100% offline, sem algoritmos invasivos te espionando."
            }
        }
    }

    /**
     * Process conversational inputs from the user and respond with sovereign wit & actions,
     * morphing vocabulary, dialect, and persona according to the active VaultTheme.
     */
    fun respondToUserQuery(
        query: String,
        overview: ListeningOverview,
        songsCount: Int,
        playlists: List<Playlist>,
        themeConfig: VaultThemeConfig? = null
    ): HermesMessage {
        val q = query.trim().lowercase()
        val petSender = themeConfig?.lexicon?.petName?.take(22) ?: "Hermes"

        val response = when {
            q.contains("ofensiva") || q.contains("streak") || q.contains("dias") -> {
                val s = overview.streakInfo.currentStreak
                val msg = when (themeConfig?.id) {
                    VaultThemeId.DOGE_SOVEREIGN ->
                        "Wow! Ofensiva de $s dias! Very fidelidade, much disciplina canina. So streak, wow!"
                    VaultThemeId.WIN95_VAPORWAVE ->
                        "SYS95 // RELATÓRIO: Uptime de $s dias registrado no CMOS. Registro do sistema 100% íntegro."
                    VaultThemeId.TERRA_BRASILIS ->
                        "Ofensiva de $s dias fincada como raiz de figueira. Disciplina e resistência inabaláveis nesta terra."
                    VaultThemeId.MONOLITH_NULL ->
                        "000000. $s ciclos ininterruptos. Silêncio absoluto mantido."
                    VaultThemeId.ACID_PROTOCOL ->
                        "ESTABILIDADE DE NÚCLEO: $s dias de contenção radiológica contínua sem vazamento acústico."
                    VaultThemeId.ELDRITCH_CATHEDRAL ->
                        "A chama da fogueira arde há $s vigílias sagradas. A catedral gótica acolhe vossa constância."
                    VaultThemeId.APOLLO_1970 ->
                        "HOUSTON // TELEMETRIA: Missão em T+$s dias com todos os sistemas e computadores AGC nominais."
                    VaultThemeId.NEO_KYOTO_ZERO ->
                        "Honra do clã: $s dias de corte limpo e disciplina samurai irrepreensível."
                    VaultThemeId.WEYLAND_DEEP_SPACE ->
                        "MU-TH-UR 6000: $s dias de operação interestelar com parâmetros biológicos e auditivos estáveis."
                    VaultThemeId.SOVEREIGN_ARCHON ->
                        "Supremo Arconte, vosso império sonoro registra $s sóis de soberania celestial absoluta."
                    else -> if (overview.streakInfo.isTodayCompleted) {
                        "Sua ofensiva está em $s dias seguidos 🔥! A meta de hoje já foi batida. Continue firme amanhã!"
                    } else {
                        "Você está com $s dias de ofensiva. Ainda faltam alguns minutos para bater a meta de hoje e proteger a chama!"
                    }
                }
                HermesMessage(petSender, msg, actionType = HermesActionType.SHOW_STREAK)
            }

            q.contains("organiz") || q.contains("pasta") || q.contains("arrum") -> {
                val msg = when (themeConfig?.id) {
                    VaultThemeId.DOGE_SOVEREIGN ->
                        "Such organização! Posso guardar todas as $songsCount músicas nos 4 potes dourados de petiscos sonoros. Muito bom!"
                    VaultThemeId.WIN95_VAPORWAVE ->
                        "MKDIR C:\\AETHER\\PASTAS. Deseja desfragmentar e categorizar as $songsCount faixas em diretórios do sistema?"
                    VaultThemeId.ACID_PROTOCOL ->
                        "PROTOCOLO DE DESCONTAMINAÇÃO: Separar $songsCount amostras sonoras em 4 câmaras de biossegurança isoladas."
                    VaultThemeId.SOVEREIGN_ARCHON ->
                        "Consagrar as $songsCount relíquias sonoras nas 4 ordens celestiais do Arconte Supremo? Basta ordenar."
                    else ->
                        "Posso separar sua biblioteca inteira nas 4 categorias de elite (Cristãs Cantadas, Playback, Dia a Dia e Reuniões) agora mesmo. Basta autorizar!"
                }
                HermesMessage(
                    petSender,
                    msg,
                    actionType = HermesActionType.AUTO_ORGANIZE_FOLDERS
                )
            }

            q.contains("o que ouvir") || q.contains("recomenda") || q.contains("tocar") || q.contains("sugestão") -> {
                val top = overview.topSongs.firstOrNull()
                val msg = when (themeConfig?.id) {
                    VaultThemeId.DOGE_SOVEREIGN ->
                        if (top != null) "Very música: '${top.title}'. Much som, so lossless! Tocar no shuffle dos bons garotos?"
                        else "Much silêncio! Que tal apertar o play e latir no ritmo?"
                    VaultThemeId.APOLLO_1970 ->
                        if (top != null) "DSKY PROGRAM 42: '${top.title}' de ${top.artist}. Iniciar transmissão de áudio para a cápsula?"
                        else "Comutador em posição RUN. Sugiro abrir o banco de dados AGC no modo aleatório."
                    VaultThemeId.SOVEREIGN_ARCHON ->
                        if (top != null) "A melodia '${top.title}' ascendeu ao trono dos Arcontes (${top.playCount} oferendas). Iniciar ritual em ouro?"
                        else "As esferas cósmicas aguardam vosso comando. Iniciemos o banquete acústico no shuffle."
                    else ->
                        if (top != null) {
                            "Sua faixa mais tocada no momento é '${top.title}' de ${top.artist} (${top.playCount}x). Quer que eu dispare suas favoritas no shuffle?"
                        } else {
                            "Que tal abrir a pasta 'Dia a Dia' e deixar o Aether Vault guiar sua tarde no shuffle?"
                        }
                }
                HermesMessage(
                    petSender,
                    msg,
                    actionType = HermesActionType.PLAY_FAVORITES
                )
            }

            q.contains("xp") || q.contains("rank") || q.contains("nível") || q.contains("nivel") -> {
                val rank = overview.rankTier
                val msg = when (themeConfig?.id) {
                    VaultThemeId.SOVEREIGN_ARCHON ->
                        "Vossa Excelência Arconte detém Rank LVL ${rank.level} • ${rank.title} com ${overview.xp} XP de autoridade cósmica."
                    VaultThemeId.DOGE_SOVEREIGN ->
                        "Such ranking! Rank LVL ${rank.level} • ${rank.title} com ${overview.xp} petiscos de XP. So top dog!"
                    else ->
                        "Você está no Rank LVL ${rank.level} • ${rank.title} com ${overview.xp} XP acumulados. A consistência diária é o segredo para o próximo nível!"
                }
                HermesMessage(petSender, msg)
            }

            q.contains("filosof") || q.contains("frase") || q.contains("estóic") || q.contains("estoic") || q.contains("conselho") -> {
                val quotes = listOf(
                    "“Não nos perturbam as coisas, mas a opinião que temos delas.” — Epicteto. Deixe a música acalmar sua mente.",
                    "“A arte é longa, a vida é curta.” — Mantenha seu Vault sagrado e ouça o que verdadeiramente ressoa com você.",
                    "“Aquele que tem um porquê para viver pode suportar quase qualquer como.” — Nietzsche. Foco na missão, Hugh!"
                )
                HermesMessage(petSender, quotes.random())
            }

            else -> {
                val defaultMsg = when (themeConfig?.id) {
                    VaultThemeId.DOGE_SOVEREIGN ->
                        "Wow. Assistente Doge Soberano online! Much offline, very áudio, so sovereign. O que deseja fazer, chefe?"
                    VaultThemeId.WIN95_VAPORWAVE ->
                        "C:\\> COMMAND.COM // Wizard 95 pronto. Digite comandos para gerenciar faixas, buffers ou ofensiva."
                    VaultThemeId.TERRA_BRASILIS ->
                        "Acústica orgânica nacional a postos. Como posso servir ao seu acervo sonoro hoje?"
                    VaultThemeId.MONOLITH_NULL ->
                        "000000. Pronto para modular a próxima frequência."
                    VaultThemeId.ACID_PROTOCOL ->
                        "HERMES-RAD // Monitor de radiação acústica operacional. Comandos autorizados no terminal."
                    VaultThemeId.ELDRITCH_CATHEDRAL ->
                        "O guardião das cinzas ouve vossos passos. Dizei vosso desejo perante o altar sombrio."
                    VaultThemeId.APOLLO_1970 ->
                        "CAPCOM Houston escutando em canal 1. Frequência desobstruída para ordens de voo."
                    VaultThemeId.NEO_KYOTO_ZERO ->
                        "A katana aguarda o golpe. Ordene e o corte das frequências será executado."
                    VaultThemeId.WEYLAND_DEEP_SPACE ->
                        "MU-TH-UR 6000 aguarda instruções de bordo. Terminal USCSS pronto para consulta."
                    VaultThemeId.SOVEREIGN_ARCHON ->
                        "Ao vosso dispor, Supremo Arconte. Toda a harmonia do santuário orbita sob vossa vontade."
                    else ->
                        "Entendido, Fundador. Sou seu assistente de bolso soberano: posso organizar suas pastas, relatar sua ofensiva ou indicar o que ouvir. Como posso ajudar?"
                }
                HermesMessage(petSender, defaultMsg)
            }
        }
        speak(response.text)
        return response
    }
}
