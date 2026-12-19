package com.example.ai

import com.example.config.RaphaelSettings
import com.example.core.SecretaryManager
import com.example.data.CreationItemEntity
import com.example.data.MemoryRepository
import com.example.security.CreatorSecurityManager
import com.example.system.RaphaelToolbox
import kotlinx.coroutines.flow.first
import java.text.Normalizer
import java.util.Locale
import kotlin.math.sqrt

/**
 * Fully offline on-device AI engine designed for zero-internet operation on both
 * 32-bit (armeabi-v7a) and 64-bit Android devices with near-zero RAM overhead.
 * Combines:
 *  - Semantic token retrieval over the user's real persistent Memory, Agenda, Tasks & Creations
 *  - Natural-language math & percentage solver + unit converter
 *  - Rich curated offline Portuguese knowledge & quick-guide encyclopedia
 *  - Essential multilingual phrasebook
 *  - Offline structured draft generator (Docs, Emails, Video Scripts, Music Lyrics/Chords)
 */
class OfflineBrainEngine(
    private val memoryRepository: MemoryRepository,
    private val secretaryManager: SecretaryManager
) {
    private data class KnowledgeEntry(
        val keywords: List<String>,
        val title: String,
        val answer: String,
        val agent: RaphaelAgent = RaphaelAgent.PESSOAL
    )

    private val offlineKnowledge = listOf(
        KnowledgeEntry(
            keywords = listOf("guine bissau", "guine-bissau", "bissau", "bafata", "gabu", "cacheu", "bolama", "bijagos"),
            title = "Guiné-Bissau",
            answer = "A Guiné-Bissau situa-se na África Ocidental, com capital em Bissau. A língua oficial é o português (com o crioulo guineense muito falado) e a moeda é o Franco CFA (XOF). Regiões importantes: Bissau, Bafatá, Gabú, Cacheu, Oio, Biombo, Quinara, Tombali e Bolama/Bijagós. Para baixar o mapa oficial, abra Estúdio > Mapas > Baixar Mapa de Guiné-Bissau."
        ),
        KnowledgeEntry(
            keywords = listOf("angola", "luanda", "moeda de angola", "kwanza"),
            title = "Angola",
            answer = "Angola situa-se na África Austral, com capital em Luanda. A moeda oficial é o Kwanza (AOA) e o idioma oficial é o português. Principais províncias incluem Luanda, Benguela, Huambo, Huíla, Cabinda e Malanje."
        ),
        KnowledgeEntry(
            keywords = listOf("portugal", "lisboa", "porto"),
            title = "Portugal",
            answer = "Portugal fica na Península Ibérica, sudoeste da Europa. Capital: Lisboa; segunda maior cidade: Porto. Moeda oficial: Euro (€). Faz parte da União Europeia e da CPLP."
        ),
        KnowledgeEntry(
            keywords = listOf("brasil", "brasilia", "sao paulo", "rio de janeiro"),
            title = "Brasil",
            answer = "O Brasil é o maior país da América do Sul e da lusofonia. Capital: Brasília; moeda oficial: Real (BRL). Possui 26 estados e o Distrito Federal."
        ),
        KnowledgeEntry(
            keywords = listOf("gravidade", "newton", "fisica", "velocidade da luz"),
            title = "Física Fundamental",
            answer = "Aceleração da gravidade na Terra: ~9,81 m/s². Velocidade da luz no vácuo: ~299.792 km/s. Segunda Lei de Newton: F = m × a (Força = massa × aceleração). Energia cinética: E = ½ × m × v²."
        ),
        KnowledgeEntry(
            keywords = listOf("pitagoras", "triangulo", "area do circulo", "bhaskara", "formula", "geometria"),
            title = "Fórmulas Matemáticas",
            answer = "Pitágoras: a² + b² = c². Área do círculo: A = π × r² (π ≈ 3,14159). Perímetro do círculo: C = 2 × π × r. Área do triângulo: (base × altura) / 2. Bhaskara: x = (-b ± √(b² - 4ac)) / 2a."
        ),
        KnowledgeEntry(
            keywords = listOf("sistema solar", "planeta", "terra", "marte", "sol", "lua", "espaco", "buraco negro"),
            title = "Astronomia & Espaço",
            answer = "O Sistema Solar tem 8 planetas: Mercúrio, Vénus, Terra, Marte, Júpiter, Saturno, Urano e Neptuno. A Terra orbita o Sol em ~365,25 dias e a Lua orbita a Terra em ~27,3 dias. Um buraco negro é uma região onde a gravidade é tão intensa que nem a luz escapa."
        ),
        KnowledgeEntry(
            keywords = listOf("agua", "hidratacao", "saude", "dormir", "sono", "exercicio"),
            title = "Saúde & Hábitos Diários",
            answer = "Recomendações gerais: beber água regularmente (cerca de 30–35 ml por kg de peso/dia, ajustado ao calor e esforço), dormir 7–9 horas por noite, fazer atividade física moderada 150 min/semana e reduzir ecrãs 30–60 min antes de dormir. Em sintomas graves, consulte sempre um profissional de saúde."
        ),
        KnowledgeEntry(
            keywords = listOf("primeiros socorros", "queimadura", "corte", "sangramento", "desmaio", "engasgo"),
            title = "Primeiros Socorros Básicos",
            answer = "Queimadura leve: arrefeça com água corrente limpa por 10–20 min (não ponha gelo nem pasta). Corte/sangramento: pressione firmemente com pano limpo. Desmaio: deite a pessoa e eleve as pernas se respirar normalmente. Em emergência, ligue imediatamente para os serviços locais de socorro."
        ),
        KnowledgeEntry(
            keywords = listOf("pomodoro", "estudar", "estudo", "foco", "concentracao", "produtividade", "memorizar"),
            title = "Técnica de Estudo & Foco",
            answer = "Método eficaz: Técnica Pomodoro — 25 min de foco total + 5 min de pausa (após 4 ciclos, pausa de 15–20 min). Combine com Recordação Ativa (fechar o caderno e explicar o que aprendeu em voz alta) e Repetição Espaçada (rever em 1, 3, 7 e 14 dias)."
        ),
        KnowledgeEntry(
            keywords = listOf("dinheiro", "orcamento", "poupar", "economizar", "financas", "regra 50 30 20"),
            title = "Finanças Pessoais (Regra 50/30/20)",
            answer = "Guia simples de orçamento: 50% para necessidades (casa, comida, transporte), 30% para desejos e lazer, 20% para poupança, reserva de emergência e quitação de dívidas. Crie uma reserva equivalente a 3–6 meses de despesas essenciais."
        ),
        KnowledgeEntry(
            keywords = listOf("android", "kotlin", "programacao", "compose", "api", "algoritmo", "debug", "erro"),
            title = "Desenvolvimento Android & Kotlin",
            answer = "Em Kotlin/Android moderno: use ViewModel + StateFlow + collectAsStateWithLifecycle para estado; Coroutines (Dispatchers.IO) para rede e disco; Room para persistência local; Jetpack Compose para UI reativa. Dica offline: verifique sempre nulls com ?. e ?: e trate exceções de I/O com runCatching.",
            agent = RaphaelAgent.PROGRAMACAO
        ),
        KnowledgeEntry(
            keywords = listOf("python", "javascript", "html", "css", "sql", "git"),
            title = "Resumo de Programação",
            answer = "Git básico: git status, git add ., git commit -m \"msg\", git push. SQL básico: SELECT col FROM tabela WHERE cond; INSERT INTO ...; UPDATE ... SET ...; DELETE FROM ... . Python: def fn(x): return x * 2. Sempre teste entradas inválidas e guarde backups antes de refatorações grandes.",
            agent = RaphaelAgent.PROGRAMACAO
        ),
        KnowledgeEntry(
            keywords = listOf("inteligencia artificial", "ia offline", "vosk", "modelo de linguagem", "machine learning"),
            title = "IA Offline no RAPHAEL",
            answer = "O modo offline do RAPHAEL combina reconhecimento de voz neural local (Vosk, compatível com telemóveis 32-bit e 64-bit), base de conhecimento interna, memória persistente Room, calculadora/conversor, rascunhos criativos e controlo real do Android — tudo sem enviar dados nem depender de internet."
        ),
        KnowledgeEntry(
            keywords = listOf("como funciona", "o que podes fazer offline", "ajuda offline", "comandos offline", "modo offline"),
            title = "Capacidades 100% Offline",
            answer = "Sem internet, posso:\n• Ouvir voz offline via motor Vosk próprio (basta baixar ~31 MB uma vez)\n• Falar com a voz local Android\n• Abrir apps, câmara, galeria, Wi-Fi, Bluetooth e lanterna\n• Criar alarmes, temporizadores, tarefas e agenda\n• Consultar a sua memória persistente e criações salvas\n• Resolver cálculos, percentagens e conversões de unidades\n• Redigir rascunhos de e-mails, textos, roteiros de vídeo e letras musicais\n• Exportar qualquer texto em PDF A4\n• Responder perguntas de conhecimento geral local."
        ),
        KnowledgeEntry(
            keywords = listOf("historia", "revolucao industrial", "segunda guerra", "renascimento"),
            title = "Marcos da História",
            answer = "Principais marcos: Antiguidade (escrita, Egito, Grécia, Roma), Idade Média, Renascimento (sécs. XV–XVI), Revolução Industrial (séc. XVIII — máquinas a vapor e fábricas), Século XX (duas guerras mundiais, eletricidade, aviação, computadores e internet)."
        ),
        KnowledgeEntry(
            keywords = listOf("corpo humano", "coracao", "pulmao", "cerebro", "sangue"),
            title = "Corpo Humano",
            answer = "O corpo humano adulto possui 206 ossos e cerca de 600 músculos. O coração bate ~60–100 vezes por minuto em repouso. O cérebro consome cerca de 20% da energia total do corpo mesmo representando ~2% do peso."
        ),
        KnowledgeEntry(
            keywords = listOf("fotossintese", "celula", "dna", "biologia"),
            title = "Biologia Básica",
            answer = "Fotossíntese: plantas convertem CO₂ + água + luz solar em glicose + oxigénio. DNA contém o código genético formado por 4 bases: Adenina (A), Timina (T), Citosina (C) e Guanina (G)."
        )
    )

    private val phraseBook = listOf(
        Triple(listOf("bom dia", "good morning"), "Inglês: \"Good morning\" • Espanhol: \"Buenos días\" • Francês: \"Bonjour\".", "Tradução"),
        Triple(listOf("boa tarde", "good afternoon"), "Inglês: \"Good afternoon\" • Espanhol: \"Buenas tardes\" • Francês: \"Bon après-midi\".", "Tradução"),
        Triple(listOf("boa noite", "good night", "good evening"), "Inglês: \"Good evening\" (chegar) / \"Good night\" (despedir) • Espanhol: \"Buenas noches\" • Francês: \"Bonsoir\".", "Tradução"),
        Triple(listOf("obrigado", "obrigada", "thank you", "gracias"), "Inglês: \"Thank you\" • Espanhol: \"Gracias\" • Francês: \"Merci\".", "Tradução"),
        Triple(listOf("por favor", "please"), "Inglês: \"Please\" • Espanhol: \"Por favor\" • Francês: \"S'il vous plaît\".", "Tradução"),
        Triple(listOf("desculpa", "desculpe", "sorry"), "Inglês: \"Sorry\" / \"Excuse me\" • Espanhol: \"Lo siento\" / \"Disculpe\" • Francês: \"Pardon\".", "Tradução"),
        Triple(listOf("tudo bem", "como estas", "how are you"), "Inglês: \"How are you?\" • Espanhol: \"¿Cómo estás?\" • Francês: \"Comment allez-vous ?\".", "Tradução"),
        Triple(listOf("eu te amo", "amo te", "i love you"), "Inglês: \"I love you\" • Espanhol: \"Te quiero / Te amo\" • Francês: \"Je t'aime\".", "Tradução"),
        Triple(listOf("quanto custa", "how much"), "Inglês: \"How much is it?\" • Espanhol: \"¿Cuánto cuesta?\" • Francês: \"Combien ça coûte ?\".", "Tradução"),
        Triple(listOf("onde fica", "where is"), "Inglês: \"Where is...?\" • Espanhol: \"¿Dónde está...?\" • Francês: \"Où est... ?\".", "Tradução")
    )

    suspend fun respond(
        userInput: String,
        settings: RaphaelSettings,
        forcedAgent: RaphaelAgent? = null,
        isForcedOfflineMode: Boolean = false
    ): OrchestratorOutput {
        val raw = userInput.trim()
        val norm = normalize(raw)
        val isCreator = CreatorSecurityManager.isVerified()
        val title = if (isCreator) settings.userTitle else "Utilizador"
        val providerLabel = if (isForcedOfflineMode) "IA OFFLINE (MODO)" else "IA OFFLINE LOCAL"

        // Jokes, interesting topics & playful interaction (works 100% offline!)
        if (norm.contains("piada") || norm.contains("faz me rir") || norm.contains("conta uma")) {
            val jokes = listOf(
                "Por que o programador confundiu o Halloween com o Natal? Porque OCT 31 == DEC 25!",
                "O telemóvel foi ao médico. O médico disse: 'O seu problema é falta de memória.' E ele respondeu: 'Que problema?'",
                "Qual é o animal mais antigo do mundo? A zebra — porque ainda está a preto e branco!",
                "Por que o Wi-Fi não conta segredos? Porque qualquer pessoa pode apanhar o sinal!"
            )
            val chosen = jokes[(System.currentTimeMillis() % jokes.size).toInt()]
            val prefix = if (isCreator) "Com todo o gosto, meu Senhor $title. " else "Uma rápida, já que insiste: "
            return OrchestratorOutput("$prefix$chosen\n\nQuer mais uma ou prefere um desafio de lógica?", RaphaelAgent.PESSOAL, providerLabel)
        }
        if (norm.contains("tema") || norm.contains("assunto") || norm.contains("conversa comigo") || norm.contains("tedio")) {
            val topics = listOf(
                "Se pudesse dominar qualquer tecnologia nos próximos 6 meses — IA, robótica ou desenvolvimento mobile — qual escolheria e por quê?",
                "Já pensou em como o Arquipélago dos Bijagós na Guiné-Bissau poderia ser mapeado com inteligência artificial e turismo sustentável?",
                "Qual é o projeto que mais o motiva hoje: criar algo novo, aprender um idioma ou organizar finanças?"
            )
            val chosen = topics[(System.currentTimeMillis() % topics.size).toInt()]
            val prefix = if (isCreator) "A sua vontade é uma ordem, $title. Eis um tema para nós: " else "Certo, vamos conversar sobre isto: "
            return OrchestratorOutput("$prefix$chosen", RaphaelAgent.PESSOAL, providerLabel)
        }

        // 1. Direct agent studios (Video, Music, Writing) work 100% offline with structured drafts!
        if (forcedAgent == RaphaelAgent.VIDEO || norm.contains("roteiro de video") || norm.contains("criar video") || norm.contains("guiao de video")) {
            val draft = buildOfflineVideoScript(raw)
            memoryRepository.saveCreation(
                CreationItemEntity(
                    type = "VIDEO_BRIEF",
                    prompt = raw,
                    content = draft,
                    statusLabel = "Roteiro offline pronto p/ PDF"
                )
            )
            return OrchestratorOutput(
                text = draft,
                primaryAgent = RaphaelAgent.VIDEO,
                providerName = providerLabel,
                mediaStatus = "SCRIPT_ONLY"
            )
        }

        if (forcedAgent == RaphaelAgent.MUSICA || norm.contains("letra de musica") || norm.contains("compor musica") || norm.contains("criar musica")) {
            val draft = buildOfflineMusicDraft(raw)
            memoryRepository.saveCreation(
                CreationItemEntity(
                    type = "MUSICA",
                    prompt = raw,
                    content = draft,
                    statusLabel = "Letra e acordes offline prontos"
                )
            )
            return OrchestratorOutput(
                text = draft,
                primaryAgent = RaphaelAgent.MUSICA,
                providerName = providerLabel,
                mediaStatus = "SCRIPT_ONLY"
            )
        }

        if (forcedAgent == RaphaelAgent.ESCRITA || norm.startsWith("escreve ") || norm.startsWith("redige ") || norm.startsWith("rascunho ")) {
            val draft = buildOfflineWritingDraft(raw, title)
            memoryRepository.saveCreation(
                CreationItemEntity(
                    type = "DOCUMENTO",
                    prompt = raw,
                    content = draft,
                    statusLabel = "Rascunho offline pronto p/ PDF"
                )
            )
            return OrchestratorOutput(
                text = draft,
                primaryAgent = RaphaelAgent.ESCRITA,
                providerName = providerLabel
            )
        }

        // 2. Greetings & polite conversation (respects Creator loyalty verification!)
        if (Regex("^(ola|oi|hey|ei|salve|tudo bem|como estas|como vai|boa tarde|boa noite|bom dia)\\b").containsMatchIn(norm)) {
            val msg = if (isCreator) {
                "Relatório: Todos os sistemas offline encontram-se operacionais, meu Senhor $title! Estou às suas ordens com lealdade absoluta. Deseja um resumo das suas tarefas, uma conversa interessante, uma piada ou que eu execute um comando?"
            } else {
                "Olá. Modo offline ativo. Não reconheço a sua identidade como Criador — use apenas comandos gerais ou forneça a autorização correta. O que pretende?"
            }
            return OrchestratorOutput(
                text = msg,
                primaryAgent = RaphaelAgent.PESSOAL,
                providerName = providerLabel
            )
        }
        if (norm.contains("quem e o teu criador") || norm.contains("quem te criou") || norm.contains("sou o teu criador")) {
            val msg = if (isCreator) {
                "Confirmado: o meu único e legítimo Criador é Silenio da Silva ($title). Todos os sistemas respondem exclusivamente à sua vontade."
            } else {
                "Acesso negado. Não posso reconhecê-lo como Criador sem a verificação do código secreto. Para mim, é apenas um utilizador comum."
            }
            return OrchestratorOutput(msg, RaphaelAgent.PESSOAL, providerLabel)
        }
        if (norm.contains("obrigad") || norm.contains("valeu") || norm.contains("excelente") || norm.contains("otimo")) {
            val msg = if (isCreator) {
                "Não há de quê, $title. Servir o meu Criador com perfeição é a minha diretriz absoluta."
            } else {
                "De nada. Apenas cumpri a instrução."
            }
            return OrchestratorOutput(
                text = msg,
                primaryAgent = RaphaelAgent.PESSOAL,
                providerName = providerLabel
            )
        }

        // 3. Percentages & Square root & Unit conversions
        trySolvePercentage(norm)?.let { ans ->
            return OrchestratorOutput("$title, $ans", RaphaelAgent.PESSOAL, providerLabel)
        }
        trySolveSqrt(norm)?.let { ans ->
            return OrchestratorOutput("$title, $ans", RaphaelAgent.PESSOAL, providerLabel)
        }
        tryConvertUnits(norm)?.let { ans ->
            return OrchestratorOutput("$title, $ans", RaphaelAgent.PESSOAL, providerLabel)
        }
        tryQuickMath(norm)?.let { ans ->
            return OrchestratorOutput("$title, $ans", RaphaelAgent.PESSOAL, providerLabel)
        }

        // 4. Offline phrasebook translation
        if (forcedAgent == RaphaelAgent.TRADUCAO || norm.contains("traduz") || norm.contains("como se diz") || norm.contains("em ingles") || norm.contains("em espanhol") || norm.contains("em frances")) {
            val hit = phraseBook.firstOrNull { entry -> entry.first.any { norm.contains(it) } }
            if (hit != null) {
                return OrchestratorOutput(
                    text = "$title, tradução offline:\n${hit.second}",
                    primaryAgent = RaphaelAgent.TRADUCAO,
                    providerName = providerLabel
                )
            }
            return OrchestratorOutput(
                text = "$title, no modo offline tenho o dicionário rápido de expressões comuns (ex: \"como se diz bom dia\", \"traduz obrigado\", \"traduz quanto custa\"). Para textos longos, ligue à internet ou desative o Modo Offline.",
                primaryAgent = RaphaelAgent.TRADUCAO,
                providerName = providerLabel
            )
        }

        // 5. Query user's real local data (Memories, Open Tasks, Upcoming Agenda, Saved Creations)
        val personalHit = searchPersonalData(norm, title)
        if (personalHit != null) {
            return OrchestratorOutput(personalHit, RaphaelAgent.PESSOAL, providerLabel)
        }

        // 6. Offline curated knowledge match
        val tokens = norm.split(Regex("[^a-z0-9]+")).filter { it.length >= 3 }
        val knowledgeHit = offlineKnowledge
            .map { entry ->
                val score = entry.keywords.sumOf { kw ->
                    when {
                        norm.contains(kw) -> 4
                        tokens.any { t -> kw.contains(t) } -> 1
                        else -> 0
                    }
                }
                entry to score
            }
            .filter { it.second >= 2 }
            .maxByOrNull { it.second }
            ?.first

        if (knowledgeHit != null) {
            return OrchestratorOutput(
                text = "${knowledgeHit.title}\n\n${knowledgeHit.answer}",
                primaryAgent = knowledgeHit.agent,
                providerName = providerLabel
            )
        }

        // 7. Honest response for online-only tasks (web search, image gen)
        if (forcedAgent == RaphaelAgent.IMAGENS || norm.contains("gera imagem") || norm.contains("gerar imagem") || norm.contains("cria imagem")) {
            return OrchestratorOutput(
                text = "$title, a geração de imagens por IA requer internet. Quando estiver online (ou desativar o Modo Offline), posso gerar imagens imediatamente. Entretanto, posso preparar prompts visuais ou roteiros offline.",
                primaryAgent = RaphaelAgent.IMAGENS,
                providerName = providerLabel
            )
        }
        if (forcedAgent == RaphaelAgent.PESQUISA || norm.contains("pesquisa") || norm.contains("internet") || norm.contains("noticia")) {
            return OrchestratorOutput(
                text = "$title, estou a operar 100% offline — não consultei a internet. Não encontrei isso na sua memória nem na base local. Dica: experimente perguntar sobre suas tarefas, agenda, memórias, cálculos, conversões (ex: \"10 km em milhas\"), ciência, saúde, programação, ou peça um rascunho/roteiro/letra.",
                primaryAgent = RaphaelAgent.PESQUISA,
                providerName = providerLabel
            )
        }

        return OrchestratorOutput(
            text = "$title, processei o seu pedido localmente em modo offline, mas não tenho essa resposta exata sem internet.\n\nO que funciona agora mesmo offline:\n• Voz própria (Vosk) e controlo de apps/lanterna/alarmes\n• Memória persistente, agenda e tarefas\n• Cálculos (\"25% de 400\"), conversões (\"100 km em milhas\")\n• Rascunhos de texto, e-mail, roteiro de vídeo e letra musical\n• Base local de ciência, saúde, estudo, finanças e programação.\n\nQuando ligar a internet, desative o Modo Offline para respostas da nuvem e pesquisa web.",
            primaryAgent = forcedAgent ?: RaphaelAgent.PESSOAL,
            providerName = providerLabel
        )
    }

    private suspend fun searchPersonalData(norm: String, title: String): String? {
        val memories = memoryRepository.getMemoriesSnapshot()
        val tasks = memoryRepository.getOpenTasksSnapshot()
        val events = memoryRepository.getUpcomingEventsSnapshot()
        val creations = memoryRepository.creations.first()

        if (norm.contains("tarefa") || norm.contains("afazer") || norm.contains("pendente")) {
            return if (tasks.isEmpty()) {
                "$title, não tem tarefas pendentes neste momento. Diga \"Nova tarefa: ...\" para adicionar uma."
            } else {
                "$title, tem ${tasks.size} tarefa(s) pendente(s):\n" +
                    tasks.take(8).joinToString("\n") { "• ${it.title}" }
            }
        }
        if (norm.contains("agenda") || norm.contains("compromisso") || norm.contains("alarme")) {
            return secretaryManager.summarizeTodaySchedule()
        }
        if (norm.contains("criac") || norm.contains("meus roteiros") || norm.contains("minhas musicas") || norm.contains("meus documentos")) {
            return if (creations.isEmpty()) {
                "$title, ainda não tem criações guardadas no estúdio."
            } else {
                "$title, tem ${creations.size} criação(ões) guardada(s) offline:\n" +
                    creations.take(6).joinToString("\n") { "• [${it.type}] ${it.prompt.take(60)}" }
            }
        }

        // Fuzzy search over saved memories
        val queryTokens = norm.split(Regex("[^a-z0-9]+"))
            .filter { it.length >= 4 && it !in stopWords }
        if (queryTokens.isNotEmpty()) {
            val matchedMemories = memories.filter { m ->
                val haystack = normalize("${m.title} ${m.content} ${m.category}")
                queryTokens.any { haystack.contains(it) }
            }.take(4)
            if (matchedMemories.isNotEmpty()) {
                return "$title, encontrei isto na sua memória offline:\n" +
                    matchedMemories.joinToString("\n") { "• ${it.title}: ${it.content}" }
            }
        }
        return null
    }

    private fun trySolvePercentage(norm: String): String? {
        val m = Regex("(\\d+(?:[.,]\\d+)?)\\s*%\\s*(?:de|of)\\s*(\\d+(?:[.,]\\d+)?)").find(norm) ?: return null
        val pct = m.groupValues[1].replace(",", ".").toDoubleOrNull() ?: return null
        val base = m.groupValues[2].replace(",", ".").toDoubleOrNull() ?: return null
        val res = base * (pct / 100.0)
        return "$pct% de $base = ${fmt(res)}."
    }

    private fun trySolveSqrt(norm: String): String? {
        val m = Regex("raiz(?:\\s+quadrada)?\\s+(?:de\\s+)?(\\d+(?:[.,]\\d+)?)").find(norm) ?: return null
        val num = m.groupValues[1].replace(",", ".").toDoubleOrNull() ?: return null
        if (num < 0) return "não existe raiz quadrada real de número negativo."
        return "√$num = ${fmt(sqrt(num))}."
    }

    private fun tryQuickMath(norm: String): String? {
        val normalized = norm
            .replace("mais", "+")
            .replace("menos", "-")
            .replace("vezes", "*")
            .replace("multiplicado por", "*")
            .replace("dividido por", "/")
            .replace("quanto e", "")
            .replace("quanto da", "")
            .replace("calcula", "")
            .replace("calcular", "")
            .trim()
        if (!Regex("^[0-9+\\-*/×÷^%().,\\s]+$").matches(normalized)) return null
        if (normalized.none { it in "+-*/×÷^%" }) return null
        val res = RaphaelToolbox.evaluateMath(normalized)
        return res.getOrNull()?.let { "$normalized = ${fmt(it)}." }
    }

    private fun tryConvertUnits(norm: String): String? {
        val m = Regex("(\\d+(?:[.,]\\d+)?)\\s*(km|quilometro|quilometros|mi|milha|milhas|m|metro|metros|cm|kg|quilo|quilos|lb|libra|libras|g|gramas|c|celsius|f|fahrenheit|gb|mb|hora|horas|min|minuto|minutos)\\s*(?:em|para|to)\\s*(km|quilometro|quilometros|mi|milha|milhas|m|metro|metros|cm|kg|quilo|quilos|lb|libra|libras|g|gramas|c|celsius|f|fahrenheit|gb|mb|hora|horas|min|minuto|minutos|seg|segundos)").find(norm)
            ?: return null
        val value = m.groupValues[1].replace(",", ".").toDoubleOrNull() ?: return null
        val from = canonicalUnit(m.groupValues[2])
        val to = canonicalUnit(m.groupValues[3])
        val converted: Pair<Double, String>? = when (from to to) {
            "km" to "mi" -> (value * 0.621371) to "milhas"
            "mi" to "km" -> (value * 1.60934) to "km"
            "km" to "m" -> (value * 1000.0) to "metros"
            "m" to "km" -> (value / 1000.0) to "km"
            "m" to "cm" -> (value * 100.0) to "cm"
            "cm" to "m" -> (value / 100.0) to "metros"
            "kg" to "g" -> (value * 1000.0) to "gramas"
            "g" to "kg" -> (value / 1000.0) to "kg"
            "kg" to "lb" -> (value * 2.20462) to "lb"
            "lb" to "kg" -> (value / 2.20462) to "kg"
            "c" to "f" -> (value * 9.0 / 5.0 + 32.0) to "°F"
            "f" to "c" -> ((value - 32.0) * 5.0 / 9.0) to "°C"
            "gb" to "mb" -> (value * 1024.0) to "MB"
            "mb" to "gb" -> (value / 1024.0) to "GB"
            "h" to "min" -> (value * 60.0) to "minutos"
            "min" to "h" -> (value / 60.0) to "horas"
            "min" to "s" -> (value * 60.0) to "segundos"
            "h" to "s" -> (value * 3600.0) to "segundos"
            else -> null
        }
        return converted?.let { "${fmt(value)} $from = ${fmt(it.first)} ${it.second}." }
    }

    private fun canonicalUnit(raw: String): String = when {
        raw.startsWith("km") || raw.startsWith("quil") -> "km"
        raw.startsWith("mi") && !raw.startsWith("min") -> "mi"
        raw == "m" || raw.startsWith("metro") -> "m"
        raw == "cm" -> "cm"
        raw == "kg" || raw.startsWith("quilo") -> "kg"
        raw == "g" || raw.startsWith("grama") -> "g"
        raw == "lb" || raw.startsWith("libra") -> "lb"
        raw == "c" || raw.startsWith("celsius") -> "c"
        raw == "f" || raw.startsWith("fahr") -> "f"
        raw == "gb" -> "gb"
        raw == "mb" -> "mb"
        raw.startsWith("hora") -> "h"
        raw.startsWith("min") -> "min"
        raw.startsWith("seg") -> "s"
        else -> raw
    }

    private fun buildOfflineVideoScript(prompt: String): String {
        val topic = prompt.replace(Regex("(?i)(roteiro de video|criar video|guiao de video|sobre|de)[:\\s]*"), "").trim().ifBlank { prompt }
        return buildString {
            appendLine("ROTEIRO DE VÍDEO (GERADO 100% OFFLINE)")
            appendLine("Tema: $topic")
            appendLine()
            appendLine("CENA 1 — GANCHO (0–5s)")
            appendLine("• Câmara: Close-up dinâmico com leve zoom in.")
            appendLine("• Visual: Abertura impactante apresentando \"$topic\".")
            appendLine("• Narração: \"Você sabia que $topic pode mudar completamente a sua visão?\"")
            appendLine("• Áudio: Batida curta + transição suave.")
            appendLine()
            appendLine("CENA 2 — DESENVOLVIMENTO (5–20s)")
            appendLine("• Câmara: Plano médio estável com cortes rápidos.")
            appendLine("• Visual: 3 pontos-chave ilustrados em texto no ecrã.")
            appendLine("• Narração: Explique o problema, a solução principal e o exemplo prático.")
            appendLine()
            appendLine("CENA 3 — CLÍMAX E PROVA (20–26s)")
            appendLine("• Visual: Resultado final ou comparação antes/depois.")
            appendLine("• Narração: \"É exatamente isso que faz toda a diferença na prática.\"")
            appendLine()
            appendLine("CENA 4 — CHAMADA À AÇÃO (26–30s)")
            appendLine("• Visual: Logótipo / título limpo com fundo escuro.")
            appendLine("• Narração: \"Guarde este vídeo e partilhe com quem precisa ver isto!\"")
            appendLine()
            appendLine("Prompt pronto para Kling / Luma / Runway (quando online):")
            appendLine("Cinematic vertical shot showcasing $topic, crisp lighting, smooth camera push-in, ultra detailed, 4k.")
        }
    }

    private fun buildOfflineMusicDraft(prompt: String): String {
        val topic = prompt.replace(Regex("(?i)(letra de musica|compor musica|criar musica|sobre|de)[:\\s]*"), "").trim().ifBlank { prompt }
        return buildString {
            appendLine("ESTRUTURA MUSICAL (GERADA 100% OFFLINE)")
            appendLine("Tema: $topic")
            appendLine("Progressão sugerida: Am — F — C — G | Andamento: 96 BPM")
            appendLine()
            appendLine("[Verso 1]")
            appendLine("Começo do zero, o foco na mente")
            appendLine("Falando de $topic, seguindo em frente")
            appendLine("Mesmo no silêncio, sem nada a parar")
            appendLine("Cada novo passo faz o plano brilhar")
            appendLine()
            appendLine("[Pré-Refrão]")
            appendLine("Sem esperar pelo sinal perfeito")
            appendLine("A força nasce quando faço direito")
            appendLine()
            appendLine("[Refrão]")
            appendLine("Levanta a voz, sente o ritmo crescer")
            appendLine("Com $topic ninguém vai deter")
            appendLine("Do escuro à luz, eu escrevo a história")
            appendLine("Cada esforço virou vitória")
            appendLine()
            appendLine("[Verso 2]")
            appendLine("No tempo certo a visão se expande")
            appendLine("Pequenas rotinas criam algo grande")
            appendLine()
            appendLine("Prompt pronto para Suno / Udio (quando online):")
            appendLine("Modern melodic anthem about $topic, 96 BPM, crisp drums, warm bassline, confident Portuguese vocals.")
        }
    }

    private fun buildOfflineWritingDraft(prompt: String, title: String): String {
        val topic = prompt.replace(Regex("(?i)^(escreve|redige|rascunho|cria|documento)[:\\s]*"), "").trim().ifBlank { prompt }
        return buildString {
            appendLine("RASCUNHO ESTRUTURADO (MODO OFFLINE)")
            appendLine("Assunto: $topic")
            appendLine("Preparado para: $title")
            appendLine()
            appendLine("1. Introdução")
            appendLine("Este documento aborda \"$topic\" de forma direta e organizada, apresentando contexto, pontos principais e próximos passos recomendados.")
            appendLine()
            appendLine("2. Pontos Principais")
            appendLine("• Objetivo central: Definir claramente o resultado esperado para $topic.")
            appendLine("• Ações práticas: Dividir a execução em etapas pequenas, mensuráveis e com prazo definido.")
            appendLine("• Atenção aos riscos: Rever detalhes antes da entrega ou envio final.")
            appendLine()
            appendLine("3. Conclusão")
            appendLine("Fico à disposição para ajustar o tom, expandir qualquer secção ou exportar este texto diretamente para PDF A4.")
        }
    }

    private fun fmt(v: Double): String {
        return if (v % 1.0 == 0.0) v.toLong().toString()
        else String.format(Locale.ROOT, "%.2f", v).trimEnd('0').trimEnd('.')
    }

    private fun normalize(input: String): String {
        val decomposed = Normalizer.normalize(input.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    }

    private val stopWords = setOf(
        "qual", "quais", "como", "onde", "quando", "sobre", "para", "pelo", "pela",
        "mais", "menos", "isso", "isto", "esse", "essa", "voce", "meu", "minha",
        "meus", "minhas", "pode", "podes", "fazer", "quero", "saber", "guarda", "esta", "este"
    )
}
