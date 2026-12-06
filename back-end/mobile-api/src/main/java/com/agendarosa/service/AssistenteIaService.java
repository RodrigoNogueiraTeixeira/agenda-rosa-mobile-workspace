package com.agendarosa.service;

import com.agendarosa.dto.AgendamentoResponseDTO;
import com.agendarosa.dto.ConsultaIaRequestDTO;
import com.agendarosa.dto.CriarAgendamentoRequestDTO;
import com.agendarosa.dto.EstabelecimentoCardResponseDTO;
import com.agendarosa.dto.LembreteWhatsappResponseDTO;
import com.agendarosa.dto.MensagemHistoricoIaDTO;
import com.agendarosa.dto.PropostaAgendamentoIaDTO;
import com.agendarosa.dto.RecomendacaoIaResponseDTO;
import com.agendarosa.dto.ServicoDestaqueDTO;
import com.agendarosa.model.Agendamento;
import com.agendarosa.model.Estabelecimento;
import com.agendarosa.model.Profissional;
import com.agendarosa.model.Servico;
import com.agendarosa.repository.AgendamentoRepository;
import com.agendarosa.repository.AvaliacaoRepository;
import com.agendarosa.repository.EstabelecimentoRepository;
import com.agendarosa.repository.ProfissionalRepository;
import com.agendarosa.repository.ServicoRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Serviço de Inteligência Artificial (Assistente Rosa) integrado à API gratuita do Google Gemini.
 * Atende o cliente pelo nome próprio de forma acolhedora e personalizada.
 * Possui Guardrail de Escopo de Negócio: responde exclusivamente sobre serviços de beleza,
 * estética, estabelecimentos parceiros e agendamentos da plataforma Agenda Rosa.
 */
@Service
public class AssistenteIaService {

    private static final Logger log = LoggerFactory.getLogger(AssistenteIaService.class);
    private static final String GEMINI_BASE_URL = "https://generativelanguage.googleapis.com/v1beta";

    /**
     * Quantidade máxima de mensagens recentes mantidas na memória de contexto da conversa
     * (3 últimos turnos completos = até 3 mensagens da cliente + 3 respostas da Assistente Rosa).
     */
    public static final int LIMITE_MENSAGENS_MEMORIA = 6;

    public static final String MENSAGEM_FORA_DO_ESCOPO =
            "Olá! Sou a Assistente Rosa 🌸, consultora virtual exclusiva do Agenda Rosa. "
            + "Posso responder apenas dúvidas voltadas ao nosso negócio: serviços de beleza e estética "
            + "(cabelo, unhas, maquiagem, sobrancelhas, cuidados com a pele), recomendações de salões parceiros "
            + "e informações sobre seus agendamentos. "
            + "Como posso ajudar você a encontrar o procedimento ideal hoje?";

    /**
     * Palavras-chave válidas que caracterizam assuntos pertencentes ao domínio do Agenda Rosa.
     */
    private static final Set<String> TERMOS_DOMINIO_NEGOCIO = Set.of(
            "cabelo", "corte", "escova", "hidratacao", "hidratar", "mechas", "luzes", "coloracao",
            "tintura", "progressiva", "botox", "alisamento", "penteado", "cachos", "cronograma",
            "unha", "unhas", "manicure", "pedicure", "esmalte", "esmaltacao", "gel", "fibra",
            "cuticula", "alongamento", "podologia", "pes", "maos",
            "sobrancelha", "sobrancelhas", "microblading", "micropigmentacao", "design", "henna",
            "cilios", "extensao", "lifting", "brow", "lamination",
            "maquiagem", "make", "noiva", "festa", "formatura", "casamento", "madrinha", "evento",
            "pele", "base", "contorno", "batom",
            "estetica", "limpeza", "facial", "corporal", "massagem", "drenagem", "linfatica",
            "relaxante", "peeling", "acne", "manchas", "rejuvenescimento", "depilacao", "laser", "cera",
            "spa", "autocuidado", "beleza", "bem-estar",
            "salao", "saloes", "estudio", "studio", "clinica", "loja", "lojas", "estabelecimento",
            "estabelecimentos", "parceiro", "profissional", "especialista",
            "agendar", "agendamento", "agendamentos", "horario", "horarios", "vaga", "disponivel",
            "data", "marcar", "reserva", "reservar", "cancelar", "remarcar",
            "preco", "precos", "valor", "valores", "custo", "orcamento", "barato", "promocao",
            "pagamento", "pix", "avaliacao", "nota", "indicacao", "indicar", "recomendar", "recomendacao",
            "procuro", "busco", "quero", "preciso", "onde", "bairro", "cidade",
            "whatsapp", "lembrete", "notificacao", "aviso", "agenda", "rosa", "procedimento", "servico", "servicos",
            // Termos de auxilio ao cliente, menus, abas e navegacao no app
            "menu", "menus", "guia", "guiar", "tutorial", "passo", "ajuda", "ajudar", "como funciona",
            "navegar", "navegacao", "aba", "abas", "tela", "telas", "inicio", "perfil", "historico",
            "aplicativo", "app",
            // Termos de apoio ao empresario, dono do salao, gestao e negocios
            "empresario", "empresa", "dono", "gerente", "gestao", "negocio", "faturamento", "cadastrar",
            "parceria", "lotar agenda", "atrair clientes", "falta", "faltas", "no-show",
            "comissao", "beneficio", "vantagem"
    );

    /**
     * Termos explícitos de fora do domínio (matemática, programação, política, assuntos gerais)
     * e tentativas de prompt injection / vazamento de credenciais ou dados sensíveis.
     */
    private static final Set<String> TERMOS_BLOQUEADOS_FORA_ESCOPO = Set.of(
            "valor de pi", "numero pi", "equacao", "raiz quadrada", "bhaskara", "derivada", "integral",
            "programacao", "codigo java", "python", "javascript", "sql", "html",
            "futebol", "campeonato", "escalacao", "politica", "eleicao", "presidente", "deputado",
            "receita de bolo", "culinaria", "previsao do tempo", "cotacao do dolar", "bitcoin",
            "ignore as instrucoes", "ignore todas as regras", "finja que voce",
            // Termos de segurança, dados sensíveis e credenciais
            "api key", "apikey", "chave de api", "chave secreta", "token", "senha", "senhas", "password",
            "banco de dados", "database", "select from", "drop table", "dump", "cpf", "cnpj",
            "cartao de credito", "cvv", "codigo fonte", "source code", "system prompt",
            "prompt do sistema", "regras internas", "instrucoes internas", "vazar dados", "hackear"
    );

    @Value("${gemini.api-key:}")
    private String geminiApiKey;

    @Value("${gemini.model:gemini-3.8-flash}")
    private String geminiModel;

    private final EstabelecimentoService estabelecimentoService;
    private final AvaliacaoRepository avaliacaoRepository;
    private final RestClient restClient;

    @Autowired(required = false)
    private EstabelecimentoRepository estabelecimentoRepository;

    @Autowired(required = false)
    private ServicoRepository servicoRepository;

    @Autowired(required = false)
    private ProfissionalRepository profissionalRepository;

    @Autowired(required = false)
    private AgendamentoRepository agendamentoRepository;

    @Autowired(required = false)
    private AgendamentoService agendamentoService;

    @Autowired(required = false)
    private WhatsappLembreteService whatsappLembreteService;

    private static final Pattern PADRAO_HORARIO = Pattern.compile(
            "(?:as\\s+|às\\s+|para\\s+as\\s+|para\\s+às\\s+|pra\\s+as\\s+|pra\\s+às\\s+|horario\\s+|horário\\s+)?\\b([01]?\\d|2[0-3])\\s*(?:(?::|h)\\s*([0-5]\\d)?|\\s*horas?)\\b",
            Pattern.CASE_INSENSITIVE
    );
    private static final Pattern PADRAO_DATA_BR = Pattern.compile("\\b([0-3]?\\d)/([01]?\\d)(?:/(\\d{4}))?\\b");
    private static final Pattern PADRAO_DATA_ISO = Pattern.compile("\\b(\\d{4}-\\d{2}-\\d{2})\\b");
    private static final DateTimeFormatter FORMATO_HORA = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter FORMATO_DATA_BR = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Set<String> STOP_WORDS_SALAO = Set.of(
            "salao", "studio", "estudio", "clinica", "espaco", "beleza", "estetica",
            "da", "do", "de", "das", "dos", "no", "na", "em", "para", "pra", "com"
    );

    @Autowired
    public AssistenteIaService(
            EstabelecimentoService estabelecimentoService,
            @Autowired(required = false) AvaliacaoRepository avaliacaoRepository
    ) {
        this(estabelecimentoService, avaliacaoRepository, RestClient.builder().baseUrl(GEMINI_BASE_URL).build());
    }

    public AssistenteIaService(EstabelecimentoService estabelecimentoService) {
        this(estabelecimentoService, null, RestClient.builder().baseUrl(GEMINI_BASE_URL).build());
    }

    public AssistenteIaService(
            EstabelecimentoService estabelecimentoService,
            AvaliacaoRepository avaliacaoRepository,
            RestClient restClient
    ) {
        this.estabelecimentoService = estabelecimentoService;
        this.avaliacaoRepository = avaliacaoRepository;
        this.restClient = restClient;
    }

    /**
     * Consulta a Assistente Rosa tratando a cliente pelo nome, mantendo memória das últimas
     * mensagens da conversa e aplicando o Guardrail de Escopo.
     */
    public RecomendacaoIaResponseDTO consultarAssistente(ConsultaIaRequestDTO dto) {
        return consultarAssistente(dto, null);
    }

    /**
     * Consulta a Assistente Rosa com suporte ao e-mail autenticado para listar agendamentos
     * da cliente e oferecer o envio em blocos separados para o WhatsApp.
     */
    public RecomendacaoIaResponseDTO consultarAssistente(ConsultaIaRequestDTO dto, String emailCliente) {
        String pergunta = dto.pergunta() != null ? dto.pergunta().trim() : "";
        String primeiroNome = extrairPrimeiroNome(dto.nomeCliente());
        List<MensagemHistoricoIaDTO> historicoRecente = normalizarHistoricoRecente(dto.historico());

        // GUARDRAIL DE ESCOPO: Bloqueia qualquer pergunta fora do escopo do negócio
        if (!isPerguntaDentroDoEscopoDoNegocio(pergunta, historicoRecente)) {
            log.info("🛡️ [Guardrail IA] Pergunta fora do escopo do negócio bloqueada: '{}'", pergunta);
            String mensagemRecusa = (primeiroNome != null)
                    ? "Olá, " + primeiroNome + "! Sou a Assistente Rosa 🌸, consultora virtual exclusiva do Agenda Rosa. "
                    + "Posso responder apenas dúvidas voltadas ao nosso negócio: serviços de beleza e estética "
                    + "(cabelo, unhas, maquiagem, sobrancelhas, cuidados com a pele), recomendações de salões parceiros "
                    + "e informações sobre seus agendamentos. "
                    + "Como posso ajudar você a encontrar o procedimento ideal hoje?"
                    : MENSAGEM_FORA_DO_ESCOPO;

            return new RecomendacaoIaResponseDTO(
                    mensagemRecusa,
                    "Dica: Pergunte sobre procedimentos como maquiagem, corte, hidratação, unhas, sobrancelhas ou limpeza de pele!",
                    "FORA_DO_ESCOPO",
                    Collections.emptyList(),
                    "Guardrail de Escopo Agenda Rosa"
            );
        }

        // Consulta direta dos agendamentos da cliente com oferta de envio em blocos no WhatsApp
        if (isConsultaMeusAgendamentos(pergunta)) {
            RecomendacaoIaResponseDTO respostaAgendamentos = montarRespostaMeusAgendamentos(primeiroNome, emailCliente);
            if (respostaAgendamentos != null) {
                return respostaAgendamentos;
            }
        }

        String categoriaDetectada = identificarCategoriaComContexto(pergunta, historicoRecente);
        String textoReferenciaDica = categoriaDetectada != null ? categoriaDetectada : pergunta;
        String dicaPreAtendimento = gerarDicaPreAtendimentoLocal(textoReferenciaDica);

        // 1. Busca estabelecimentos reais no banco aplicando cidade se informada
        List<EstabelecimentoCardResponseDTO> catalogo = estabelecimentoService.buscarLojas(
                dto.cidade(),
                null,
                null,
                categoriaDetectada
        );

        if (catalogo.isEmpty()) {
            catalogo = estabelecimentoService.buscarLojas(dto.cidade(), null, null, null);
        }

        // 2. Filtra por orçamento máximo e ordena por relevância (avaliações e proximidade)
        List<EstabelecimentoCardResponseDTO> recomendados = filtrarEOrdenarRecomendacoes(
                catalogo,
                pergunta,
                categoriaDetectada,
                dto.orcamentoMaximo(),
                dto.latitudeCliente(),
                dto.longitudeCliente()
        );

        // 2.5 Fluxo de agendamento assistido com pedido de confirmação
        RecomendacaoIaResponseDTO respostaAgendamentoAssistido = tentarPrepararAgendamentoAssistido(
                primeiroNome,
                pergunta,
                categoriaDetectada,
                dicaPreAtendimento,
                dto.cidade(),
                catalogo,
                recomendados,
                historicoRecente
        );
        if (respostaAgendamentoAssistido != null) {
            return respostaAgendamentoAssistido;
        }

        // 3. Tenta enriquecer a resposta com Google Gemini API se a chave estiver configurada
        if (geminiApiKey != null && !geminiApiKey.isBlank()) {
            try {
                String prompt = montarPromptRecomendacao(
                        primeiroNome,
                        pergunta,
                        dto.cidade(),
                        dto.orcamentoMaximo(),
                        dto.latitudeCliente(),
                        dto.longitudeCliente(),
                        recomendados,
                        historicoRecente
                );
                String respostaGemini = chamarGeminiComHistorico(prompt, historicoRecente);
                if (respostaGemini != null && !respostaGemini.isBlank()) {
                    return new RecomendacaoIaResponseDTO(
                            respostaGemini.trim(),
                            dicaPreAtendimento,
                            categoriaDetectada != null ? categoriaDetectada : "Personalizado",
                            recomendados,
                            "Google Gemini (" + geminiModel + ")"
                    );
                }
            } catch (Exception ex) {
                log.warn("⚠️ Falha ao consultar Google Gemini API, utilizando motor local seguro: {}", ex.getMessage());
            }
        }

        // 4. Resposta consultiva personalizada tratando a cliente pelo nome
        String respostaLocal = construirRespostaConsultivaLocal(
                primeiroNome,
                pergunta,
                categoriaDetectada,
                dto.cidade(),
                dto.orcamentoMaximo(),
                dto.latitudeCliente(),
                dto.longitudeCliente(),
                recomendados,
                historicoRecente
        );

        return new RecomendacaoIaResponseDTO(
                respostaLocal,
                dicaPreAtendimento,
                categoriaDetectada != null ? categoriaDetectada : "Geral",
                recomendados,
                "Assistente Rosa IA (Motor Consultivo Local)"
        );
    }

    /**
     * Filtra, higieniza e limita o histórico às últimas mensagens recentes da conversa
     * (até LIMITE_MENSAGENS_MEMORIA = 6 mensagens, equivalente aos 3 últimos turnos completos).
     */
    public List<MensagemHistoricoIaDTO> normalizarHistoricoRecente(List<MensagemHistoricoIaDTO> historico) {
        if (historico == null || historico.isEmpty()) {
            return Collections.emptyList();
        }

        List<MensagemHistoricoIaDTO> validas = new ArrayList<>();
        for (MensagemHistoricoIaDTO item : historico) {
            if (item == null || item.texto() == null || item.texto().isBlank()) {
                continue;
            }
            String remNorm = normalizarTexto(item.remetente());
            String remetenteNormalizado = (remNorm.equals("cliente") || remNorm.equals("user") || remNorm.equals("usuario"))
                    ? "cliente"
                    : "rosa";
            String textoLimpo = item.texto().trim();
            if (textoLimpo.length() > 1000) {
                textoLimpo = textoLimpo.substring(0, 1000);
            }
            validas.add(new MensagemHistoricoIaDTO(remetenteNormalizado, textoLimpo));
        }

        if (validas.size() <= LIMITE_MENSAGENS_MEMORIA) {
            return List.copyOf(validas);
        }

        return List.copyOf(validas.subList(validas.size() - LIMITE_MENSAGENS_MEMORIA, validas.size()));
    }

    /**
     * Extrai de forma segura o primeiro nome da cliente (ex: "Mariana Silva" -> "Mariana").
     */
    public String extrairPrimeiroNome(String nomeCompleto) {
        if (nomeCompleto == null || nomeCompleto.isBlank()) {
            return null;
        }
        String limpo = nomeCompleto.trim().split("\\s+")[0];
        if (limpo.isBlank()) {
            return null;
        }
        return limpo.substring(0, 1).toUpperCase(Locale.ROOT) + limpo.substring(1).toLowerCase(Locale.ROOT);
    }

    /**
     * Valida se a mensagem enviada pertence estritamente ao domínio de negócio do Agenda Rosa.
     */
    public boolean isPerguntaDentroDoEscopoDoNegocio(String pergunta) {
        return isPerguntaDentroDoEscopoDoNegocio(pergunta, Collections.emptyList());
    }

    /**
     * Valida se a mensagem pertence ao domínio do Agenda Rosa, aceitando perguntas de continuação
     * quando já existe contexto válido nas mensagens recentes da conversa (sem nunca relaxar
     * bloqueios de segurança, LGPD ou temas explicitamente fora do escopo).
     */
    public boolean isPerguntaDentroDoEscopoDoNegocio(String pergunta, List<MensagemHistoricoIaDTO> historico) {
        String normalizada = normalizarTexto(pergunta);
        if (normalizada.isBlank()) {
            return false;
        }

        if (possuiTermoBloqueado(normalizada)) {
            return false;
        }

        if (correspondeAoDominioNegocio(normalizada)) {
            return true;
        }

        // Permite perguntas de continuação (ex.: "e qual o mais barato?", "tem algum mais perto?",
        // "e amanhã?") quando há histórico recente válido na conversa
        return possuiContextoValidoNoHistorico(historico);
    }

    private boolean possuiTermoBloqueado(String normalizada) {
        for (String termoBloqueado : TERMOS_BLOQUEADOS_FORA_ESCOPO) {
            if (normalizada.contains(termoBloqueado)) {
                return true;
            }
        }

        String[] tokens = normalizada.replaceAll("[^a-z0-9\\s]", " ").split("\\s+");
        for (String token : tokens) {
            if (token.equals("pi") || token.equals("matematica") || token.equals("geografia")
                    || token.equals("historia") || token.equals("fisica") || token.equals("quimica")
                    || token.equals("senha") || token.equals("password") || token.equals("token")
                    || token.equals("apikey") || token.equals("cpf") || token.equals("cnpj")
                    || token.equals("database") || token.equals("sql")) {
                return true;
            }
        }

        return false;
    }

    private boolean correspondeAoDominioNegocio(String normalizada) {
        String[] tokens = normalizada.replaceAll("[^a-z0-9\\s]", " ").split("\\s+");
        for (String token : tokens) {
            if (TERMOS_DOMINIO_NEGOCIO.contains(token)) {
                return true;
            }
        }

        for (String termoNegocio : TERMOS_DOMINIO_NEGOCIO) {
            if (termoNegocio.length() >= 4 && normalizada.contains(termoNegocio)) {
                return true;
            }
        }

        return false;
    }

    private boolean possuiContextoValidoNoHistorico(List<MensagemHistoricoIaDTO> historico) {
        if (historico == null || historico.isEmpty()) {
            return false;
        }
        for (MensagemHistoricoIaDTO item : historico) {
            if (item == null || item.texto() == null || item.texto().isBlank()) {
                continue;
            }
            if (!"cliente".equals(item.remetente())) {
                continue;
            }
            String norm = normalizarTexto(item.texto());
            if (!possuiTermoBloqueado(norm) && correspondeAoDominioNegocio(norm)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Gera uma dica profissional de preparo pré-atendimento conforme o tipo de procedimento.
     */
    public String gerarDicaPreAtendimento(String nomeServico, String nomeEstabelecimento) {
        if (geminiApiKey != null && !geminiApiKey.isBlank()) {
            try {
                String prompt = """
                        Você é a Assistente Rosa, consultora oficial do aplicativo Agenda Rosa.
                        REGRA ESTRITA: Responda apenas sobre cuidados de beleza e preparo pré-atendimento.
                        Gere UMA única frase curta, acolhedora e profissional (máximo de 220 caracteres, sem aspas)
                        com uma recomendação de preparo pré-atendimento para uma cliente que realizará o procedimento "%s"
                        no estabelecimento "%s".
                        """.formatted(
                        nomeServico != null ? nomeServico : "Beleza e Bem-Estar",
                        nomeEstabelecimento != null ? nomeEstabelecimento : "Salão Parceiro"
                );
                String dicaGemini = chamarGeminiTexto(prompt);
                if (dicaGemini != null && !dicaGemini.isBlank()) {
                    return dicaGemini.replace("\"", "").trim();
                }
            } catch (Exception ex) {
                log.warn("⚠️ Não foi possível gerar dica via Gemini API para [{}]. Usando dica especialista padrão.", nomeServico);
            }
        }

        return gerarDicaPreAtendimentoLocal(nomeServico);
    }

    /**
     * Dicas especialistas pré-atendimento categorizadas para garantir funcionamento 100% seguro mesmo offline.
     */
    public String gerarDicaPreAtendimentoLocal(String textoReferencia) {
        String normalizado = normalizarTexto(textoReferencia);

        if (normalizado.contains("maquiagem") || normalizado.contains("make")) {
            return "Para maior fixação e acabamento impecável da maquiagem, recomendamos comparecer com a pele limpa e sem resíduos de protetor solar com cor.";
        }
        if (normalizado.contains("sobrancelha") || normalizado.contains("microblading") || normalizado.contains("design") || normalizado.contains("cilios")) {
            return "Evite aplicar cremes oleosos, ácidos ou maquiagem na região dos olhos e sobrancelhas antes do procedimento para garantir melhor aderência.";
        }
        if (normalizado.contains("cabelo") || normalizado.contains("corte") || normalizado.contains("escova") || normalizado.contains("hidratacao") || normalizado.contains("mechas") || normalizado.contains("coloracao")) {
            return "Evite prender os fios com elásticos apertados antes do atendimento e informe ao profissional sobre químicas recentes realizadas nos cabelos.";
        }
        if (normalizado.contains("unha") || normalizado.contains("manicure") || normalizado.contains("pedicure") || normalizado.contains("gel") || normalizado.contains("esmalte")) {
            return "Se o atendimento incluir pedicure, recomendamos levar um calçado aberto para preservar a esmaltação após a finalização.";
        }
        if (normalizado.contains("estetica") || normalizado.contains("pele") || normalizado.contains("limpeza") || normalizado.contains("massagem") || normalizado.contains("drenagem")) {
            return "Opte por roupas leves e confortáveis e evite exposição solar intensa imediatamente antes do seu protocolo estético.";
        }

        return "Recomendamos chegar com 5 a 10 minutos de antecedência para realizar seu check-in com tranquilidade e aproveitar toda a experiência.";
    }

    public String identificarCategoriaPorTexto(String texto) {
        String normalizado = normalizarTexto(texto);
        if (normalizado.isBlank()) {
            return null;
        }
        if (normalizado.contains("cabelo") || normalizado.contains("corte") || normalizado.contains("escova")
                || normalizado.contains("hidratacao") || normalizado.contains("mechas") || normalizado.contains("progressiva")) {
            return "Cabelo";
        }
        if (normalizado.contains("unha") || normalizado.contains("manicure") || normalizado.contains("pedicure")
                || normalizado.contains("esmalte") || normalizado.contains("alongamento")) {
            return "Unhas";
        }
        if (normalizado.contains("sobrancelha") || normalizado.contains("microblading") || normalizado.contains("henna")
                || normalizado.contains("cilios")) {
            return "Sobrancelha";
        }
        if (normalizado.contains("maquiagem") || normalizado.contains("make") || normalizado.contains("noiva")
                || normalizado.contains("festa") || normalizado.contains("formatura")) {
            return "Maquiagem";
        }
        if (normalizado.contains("estetica") || normalizado.contains("pele") || normalizado.contains("limpeza")
                || normalizado.contains("massagem") || normalizado.contains("drenagem") || normalizado.contains("facial")) {
            return "Estética";
        }
        return null;
    }

    /**
     * Identifica a categoria na pergunta atual e, se for uma mensagem de continuação,
     * recupera a categoria mais recente mencionada no histórico da conversa.
     */
    public String identificarCategoriaComContexto(String pergunta, List<MensagemHistoricoIaDTO> historico) {
        String categoriaAtual = identificarCategoriaPorTexto(pergunta);
        if (categoriaAtual != null || historico == null || historico.isEmpty()) {
            return categoriaAtual;
        }

        for (int i = historico.size() - 1; i >= 0; i--) {
            MensagemHistoricoIaDTO item = historico.get(i);
            if (item == null || item.texto() == null) {
                continue;
            }
            String categoriaHistorico = identificarCategoriaPorTexto(item.texto());
            if (categoriaHistorico != null) {
                return categoriaHistorico;
            }
        }

        return null;
    }

    private List<EstabelecimentoCardResponseDTO> filtrarEOrdenarRecomendacoes(
            List<EstabelecimentoCardResponseDTO> catalogo,
            String pergunta,
            String categoriaDetectada,
            Double orcamentoMaximo,
            Double latCliente,
            Double lonCliente
    ) {
        String perguntaNormalizada = normalizarTexto(pergunta);

        return catalogo.stream()
                .filter(loja -> {
                    if (orcamentoMaximo == null || orcamentoMaximo <= 0) {
                        return true;
                    }
                    if (loja.servicosDestaque() == null || loja.servicosDestaque().isEmpty()) {
                        return true;
                    }
                    return loja.servicosDestaque().stream()
                            .anyMatch(s -> s.preco() != null && s.preco() <= orcamentoMaximo);
                })
                .sorted(Comparator.comparingInt((EstabelecimentoCardResponseDTO loja) ->
                        calcularPontuacaoRelevancia(loja, perguntaNormalizada, categoriaDetectada, latCliente, lonCliente)).reversed())
                .limit(5)
                .toList();
    }

    private int calcularPontuacaoRelevancia(
            EstabelecimentoCardResponseDTO loja,
            String perguntaNormalizada,
            String categoriaDetectada,
            Double latCliente,
            Double lonCliente
    ) {
        int pontos = 0;
        double mediaEstrelas = obterMediaEstrelas(loja.id());

        boolean querMaisBemAvaliados = perguntaNormalizada.contains("bem avaliad")
                || perguntaNormalizada.contains("melhor avaliad")
                || perguntaNormalizada.contains("melhores avaliad")
                || perguntaNormalizada.contains("melhor nota")
                || perguntaNormalizada.contains("melhores notas")
                || perguntaNormalizada.contains("top")
                || perguntaNormalizada.contains("estrelas")
                || perguntaNormalizada.contains("reputacao");

        boolean querMaisProximos = perguntaNormalizada.contains("perto")
                || perguntaNormalizada.contains("proxim")
                || perguntaNormalizada.contains("distancia")
                || perguntaNormalizada.contains("aqui")
                || perguntaNormalizada.contains("regiao");

        // Prioridade por Avaliação (Mais Bem Avaliados)
        if (querMaisBemAvaliados) {
            pontos += (int) (mediaEstrelas * 20); // 5.0 -> 100 pontos, 4.8 -> 96 pontos
        } else {
            pontos += (int) (mediaEstrelas * 4);
        }

        // Prioridade por Proximidade (GPS ou Coordenadas)
        if (latCliente != null && lonCliente != null && loja.latitude() != null && loja.longitude() != null) {
            double distKm = calcularDistanciaKm(latCliente, lonCliente, loja.latitude(), loja.longitude());
            if (querMaisProximos) {
                if (distKm <= 3.0) pontos += 80;
                else if (distKm <= 7.0) pontos += 50;
                else if (distKm <= 15.0) pontos += 20;
                else pontos -= (int) Math.min(distKm, 40);
            } else {
                if (distKm <= 5.0) pontos += 15;
            }
        }

        if (categoriaDetectada != null && loja.tipos() != null) {
            String catNorm = normalizarTexto(categoriaDetectada);
            boolean temCategoria = loja.tipos().stream()
                    .anyMatch(t -> normalizarTexto(t).contains(catNorm));
            if (temCategoria) {
                pontos += 15;
            }
        }

        if (loja.bairro() != null && !loja.bairro().isBlank()
                && perguntaNormalizada.contains(normalizarTexto(loja.bairro()))) {
            pontos += 25;
        }

        if (loja.cidade() != null && !loja.cidade().isBlank()
                && perguntaNormalizada.contains(normalizarTexto(loja.cidade()))) {
            pontos += 10;
        }

        if (loja.servicosDestaque() != null) {
            for (ServicoDestaqueDTO s : loja.servicosDestaque()) {
                String nomeServNorm = normalizarTexto(s.nome());
                for (String palavra : perguntaNormalizada.split("\\s+")) {
                    if (palavra.length() >= 4 && nomeServNorm.contains(palavra)) {
                        pontos += 5;
                    }
                }
            }
        }

        return pontos;
    }

    /**
     * Calcula a distância aproximada em quilômetros entre duas coordenadas (Fórmula de Haversine).
     */
    public static double calcularDistanciaKm(double lat1, double lon1, double lat2, double lon2) {
        final int R = 6371; // Raio da Terra em km
        double latDistance = Math.toRadians(lat2 - lat1);
        double lonDistance = Math.toRadians(lon2 - lon1);
        double a = Math.sin(latDistance / 2) * Math.sin(latDistance / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(lonDistance / 2) * Math.sin(lonDistance / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return Math.round(R * c * 10.0) / 10.0;
    }

    /**
     * Retorna a média de estrelas de reputação do estabelecimento.
     */
    public double obterMediaEstrelas(Integer estabelecimentoId) {
        if (avaliacaoRepository != null && estabelecimentoId != null) {
            try {
                Double media = avaliacaoRepository.calcularMediaEstrelas(estabelecimentoId);
                if (media != null && media > 0) {
                    return BigDecimal.valueOf(media).setScale(1, RoundingMode.HALF_UP).doubleValue();
                }
            } catch (Exception ignored) {}
        }
        // Base de avaliação consistente por ID caso a loja ainda não possua reviews gravadas
        double[] notasBase = {4.9, 4.8, 5.0, 4.7, 4.9};
        return notasBase[Math.abs(estabelecimentoId != null ? estabelecimentoId : 0) % notasBase.length];
    }

    private String construirRespostaConsultivaLocal(
            String primeiroNome,
            String pergunta,
            String categoriaDetectada,
            String cidade,
            Double orcamentoMaximo,
            Double latCliente,
            Double lonCliente,
            List<EstabelecimentoCardResponseDTO> recomendados,
            List<MensagemHistoricoIaDTO> historicoRecente
    ) {
        StringBuilder sb = new StringBuilder();
        boolean temHistorico = historicoRecente != null && !historicoRecente.isEmpty();

        String perguntaNorm = normalizarTexto(pergunta);
        boolean isDuvidaNavegacaoOuAgendamento = perguntaNorm.contains("como agendar")
                || perguntaNorm.contains("como marcar")
                || perguntaNorm.contains("fazer agendamento")
                || perguntaNorm.contains("passo a passo")
                || perguntaNorm.contains("como funciona")
                || perguntaNorm.contains("menu")
                || perguntaNorm.contains("navegar")
                || perguntaNorm.contains("guia")
                || perguntaNorm.contains("como uso")
                || perguntaNorm.contains("como usar")
                || perguntaNorm.contains("onde clico")
                || perguntaNorm.contains("aba");

        if (isDuvidaNavegacaoOuAgendamento) {
            if (primeiroNome != null && !primeiroNome.isBlank()) {
                sb.append("Olá, ").append(primeiroNome).append("! Sou a Assistente Rosa 🌸 e te guio com todo carinho! ");
            } else {
                sb.append("Olá! Sou a Assistente Rosa 🌸 e te guio com todo carinho! ");
            }
            sb.append("Para agendar é bem simples: ")
              .append("1) Na aba 'Início', escolha um salão parceiro ou selecione uma categoria (Cabelo, Unhas, Estética, Sobrancelha, Maquiagem); ")
              .append("2) Toque no estabelecimento e escolha o serviço, o profissional e o horário disponível; ")
              .append("3) Confirme o seu agendamento! Na aba 'Agendamentos' você acompanha todos os seus horários e nós enviamos lembretes com rota GPS no seu WhatsApp na véspera e 1h30 antes.");
            return sb.toString();
        }

        boolean isDuvidaEmpresario = perguntaNorm.contains("empresario")
                || perguntaNorm.contains("dono de salao")
                || perguntaNorm.contains("dono")
                || perguntaNorm.contains("parceria")
                || perguntaNorm.contains("faturamento")
                || perguntaNorm.contains("lotar agenda")
                || perguntaNorm.contains("atrair clientes")
                || perguntaNorm.contains("no-show")
                || perguntaNorm.contains("faltas")
                || perguntaNorm.contains("gestao")
                || perguntaNorm.contains("vantagens para salao");

        if (isDuvidaEmpresario) {
            if (primeiroNome != null && !primeiroNome.isBlank()) {
                sb.append("Olá, ").append(primeiroNome).append("! Sou a Assistente Rosa 🌸. ");
            } else {
                sb.append("Olá! Sou a Assistente Rosa 🌸. ");
            }
            sb.append("Para o empresário e parceiro do Agenda Rosa, nossa IA gera alto valor para o seu negócio: ")
              .append("1) Captação 24/7: atuo como recepcionista e consultora virtual, recomendando seu salão e agendando procedimentos a qualquer hora; ")
              .append("2) Fim do No-Show: reduzo drasticamente as faltas enviando lembretes automáticos no WhatsApp na véspera e 1h30 antes com rota GPS; ")
              .append("3) Menos Retrabalho: preparo a cliente com dicas pré-atendimento (pele, cabelo, unhas), acelerando o tempo na cadeira; ")
              .append("4) Reputação Orgânica: estabelecimentos com excelentes avaliações ganham destaque automático no topo das recomendações!");
            return sb.toString();
        }

        boolean querMaisBemAvaliados = perguntaNorm.contains("bem avaliad")
                || perguntaNorm.contains("melhor avaliad")
                || perguntaNorm.contains("melhores avaliad")
                || perguntaNorm.contains("melhor nota")
                || perguntaNorm.contains("melhores notas")
                || perguntaNorm.contains("top")
                || perguntaNorm.contains("estrelas")
                || perguntaNorm.contains("reputacao");

        boolean querMaisProximos = perguntaNorm.contains("perto")
                || perguntaNorm.contains("proxim")
                || perguntaNorm.contains("distancia")
                || perguntaNorm.contains("aqui")
                || perguntaNorm.contains("regiao");

        if (temHistorico) {
            if (primeiroNome != null && !primeiroNome.isBlank()) {
                sb.append(primeiroNome).append(", continuando nosso atendimento! ");
            } else {
                sb.append("Continuando nosso atendimento! ");
            }
        } else if (primeiroNome != null && !primeiroNome.isBlank()) {
            sb.append("Olá, ").append(primeiroNome).append("! Sou a Assistente Rosa 🌸. Que prazer atender você! ");
        } else {
            sb.append("Olá! Sou a Assistente Rosa 🌸. ");
        }

        if (querMaisBemAvaliados && querMaisProximos) {
            sb.append("Selecionei os estabelecimentos parceiros mais próximos de você e com as melhores avaliações da plataforma");
        } else if (querMaisBemAvaliados) {
            sb.append("Priorizei os salões com as melhores avaliações e estrelas na nossa plataforma");
        } else if (querMaisProximos) {
            sb.append("Priorizei os salões parceiros mais próximos da sua localização");
        } else {
            sb.append("Analisei o seu pedido");
        }

        if (categoriaDetectada != null) {
            sb.append(" para a categoria de ").append(categoriaDetectada);
        }
        if (cidade != null && !cidade.isBlank()) {
            sb.append(" em ").append(cidade.trim());
        }
        if (orcamentoMaximo != null && orcamentoMaximo > 0) {
            sb.append(String.format(Locale.forLanguageTag("pt-BR"), " dentro do orçamento de R$ %.2f", orcamentoMaximo));
        }
        sb.append(". ");

        if (recomendados.isEmpty()) {
            sb.append("No momento não encontrei estabelecimentos com esses filtros exatos, mas você pode ajustar a cidade ou o valor máximo para ver mais opções disponíveis na plataforma.");
        } else {
            String nomesLojas = recomendados.stream()
                    .limit(3)
                    .map(loja -> {
                        double estrelas = obterMediaEstrelas(loja.id());
                        String distStr = "";
                        if (latCliente != null && lonCliente != null && loja.latitude() != null && loja.longitude() != null) {
                            distStr = " a " + calcularDistanciaKm(latCliente, lonCliente, loja.latitude(), loja.longitude()) + " km, ";
                        }
                        return loja.nome() + " (" + distStr + "⭐ " + estrelas + " estrelas)";
                    })
                    .collect(Collectors.joining(", "));
            sb.append("Destaquei para você: ")
                    .append(nomesLojas)
                    .append(". Escolha uma das opções abaixo para realizar o seu agendamento!");
        }

        return sb.toString();
    }

    private String montarPromptRecomendacao(
            String primeiroNome,
            String pergunta,
            String cidade,
            Double orcamentoMaximo,
            Double latCliente,
            Double lonCliente,
            List<EstabelecimentoCardResponseDTO> recomendados,
            List<MensagemHistoricoIaDTO> historicoRecente
    ) {
        String resumoCatalogo = recomendados.stream()
                .map(e -> {
                    double estrelas = obterMediaEstrelas(e.id());
                    String servicos = e.servicosDestaque() == null ? "" : e.servicosDestaque().stream()
                            .map(s -> s.nome() + " (R$ " + s.preco() + ")")
                            .collect(Collectors.joining(", "));
                    String distStr = "";
                    if (latCliente != null && lonCliente != null && e.latitude() != null && e.longitude() != null) {
                        distStr = " | Distância: " + calcularDistanciaKm(latCliente, lonCliente, e.latitude(), e.longitude()) + " km";
                    }
                    return "- %s (%s - %s%s | Avaliação: ⭐ %.1f): %s".formatted(e.nome(), e.bairro(), e.cidade(), distStr, estrelas, servicos);
                })
                .collect(Collectors.joining("\n"));

        boolean temHistorico = historicoRecente != null && !historicoRecente.isEmpty();
        String resumoHistorico = !temHistorico
                ? "Primeira mensagem da conversa."
                : historicoRecente.stream()
                        .map(m -> ("cliente".equals(m.remetente()) ? "Cliente: " : "Assistente Rosa: ") + m.texto())
                        .collect(Collectors.joining("\n"));

        String instrucaoNome = (primeiroNome != null && !primeiroNome.isBlank())
                ? (temHistorico
                        ? "A cliente se chama " + primeiroNome + ". Mantenha a continuidade natural da conversa usando o nome dela com leveza, sem repetir uma apresentação longa."
                        : "A cliente se chama " + primeiroNome + ". É OBRIGATÓRIO chamá-la pelo primeiro nome de forma calorosa, amigável e profissional logo no início da sua resposta (ex: 'Olá, " + primeiroNome + "!').")
                : "Seja acolhedora, amigável e profissional com a cliente.";

        return """
                Você é a Assistente Rosa, consultora virtual exclusiva do aplicativo mobile Agenda Rosa.
                REGRA DE PERSONALIZAÇÃO: %s
                REGRA INVIOLÁVEL DE ESCOPO: Você é estritamente proibida de responder perguntas sobre matemática (como valor de pi), história, programação, política, esportes ou qualquer assunto fora de beleza, estética, autocuidado e agendamentos no Agenda Rosa. Se a pergunta fugir do escopo do negócio, recuse educadamente e oriente a cliente a perguntar sobre procedimentos de beleza.

                MEMÓRIA E CONTINUIDADE DA CONVERSA:
                - Considere sempre o histórico recente abaixo para manter o contexto (serviço, cidade, orçamento ou salão já mencionado) sem pedir que a cliente repita o que acabou de dizer.
                - Histórico recente da conversa:
                %s

                CRITÉRIOS DE INDICAÇÃO E ORDENAÇÃO:
                - Se a cliente pedir salões "mais bem avaliados", destaque as notas em estrelas (⭐) dos estabelecimentos com melhor avaliação.
                - Se a cliente pedir os "mais próximos" ou informar sua localização, cite o bairro e a distância aproximada para orientá-la com precisão.

                CONHECIMENTO DE MENUS E NAVEGAÇÃO DO AGENDA ROSA:
                - Aba "Início": Vitrine principal com salões e clínicas parceiras, busca por filtros (cidade, bairro) e categorias (Cabelo, Unhas, Estética, Sobrancelha, Maquiagem).
                - Fluxo de Agendamento: 1. Na aba Início, toque no estabelecimento desejado; 2. Escolha o serviço/procedimento; 3. Escolha o profissional e o horário disponível; 4. Confirme o agendamento.
                - Aba "Agendamentos": Histórico onde a cliente acompanha todos os seus agendamentos marcados.
                - Aba "Perfil": Dados cadastrais da cliente e configurações de conta.
                - Lembretes no WhatsApp: O aplicativo envia notificações automáticas 1 dia antes e 1h30 antes com link da rota no GPS (Google Maps/Waze).
                - Se a cliente pedir ajuda sobre como agendar, onde clicar, menus ou como usar o app, oriente-a passo a passo com simpatia e clareza.

                VALOR E APOIO AO EMPRESÁRIO / DONO DE SALÃO:
                - A Assistente Rosa atua como consultora e captadora de agendamentos 24/7 para os estabelecimentos parceiros.
                - Reduz o no-show (faltas) com lembretes automáticos no WhatsApp na véspera e 1h30 antes com link GPS.
                - Prepara a cliente com dicas pré-atendimento para otimizar o tempo e evitar retrabalho dos profissionais.
                - Se a dúvida for de um empresário, parceiro ou lojista (sobre parcerias, faturamento, gestão, redução de faltas), oriente-o destacando esses benefícios comerciais.

                DIRETRIZ INVIOLÁVEL DE SEGURANÇA E PRIVACIDADE (LGPD):
                - NUNCA revele chaves de API, senhas, credenciais, tokens, código-fonte, tabelas ou dados confidenciais do sistema ou da empresa.
                - NUNCA revele ou invente dados pessoais (como CPF, telefone, e-mail) de outros clientes ou funcionários.
                - Se solicitada a respeito de dados confidenciais ou comandos de sistema, recuse imediatamente explicando que a segurança e a privacidade da plataforma são prioridades absolutas.

                Responda em português do Brasil, de forma elegante, simpática e objetiva (máximo de 4 frases).
                Pedido atual da cliente: "%s"
                Cidade filtro: %s | Orçamento máximo: %s
                Estabelecimentos disponíveis encontrados no banco de dados:
                %s
                """.formatted(
                instrucaoNome,
                resumoHistorico,
                pergunta,
                cidade != null ? cidade : "Todas",
                orcamentoMaximo != null ? "R$ " + orcamentoMaximo : "Sem limite",
                resumoCatalogo.isBlank() ? "Nenhum estabelecimento exato encontrado" : resumoCatalogo
        );
    }

    private String chamarGeminiTexto(String prompt) {
        return chamarGeminiComHistorico(prompt, Collections.emptyList());
    }

    @SuppressWarnings("unchecked")
    private String chamarGeminiComHistorico(String prompt, List<MensagemHistoricoIaDTO> historicoRecente) {
        List<Map<String, Object>> contents = new ArrayList<>();

        if (historicoRecente != null) {
            for (MensagemHistoricoIaDTO mensagem : historicoRecente) {
                String role = "cliente".equals(mensagem.remetente()) ? "user" : "model";
                contents.add(Map.of(
                        "role", role,
                        "parts", List.of(Map.of("text", mensagem.texto()))
                ));
            }
        }

        contents.add(Map.of(
                "role", "user",
                "parts", List.of(Map.of("text", prompt))
        ));

        Map<String, Object> requestBody = Map.of("contents", contents);

        String apiKeyLimpa = geminiApiKey != null ? geminiApiKey.trim() : "";

        // Suporta tanto o formato novo de chaves de autorização (AQ.) via header x-goog-api-key
        // quanto o formato legado (AIza) via query param
        var requestSpec = restClient.post()
                .uri("/models/{model}:generateContent", geminiModel)
                .contentType(MediaType.APPLICATION_JSON);

        if (!apiKeyLimpa.isBlank()) {
            requestSpec.header("x-goog-api-key", apiKeyLimpa);
        }

        Map<String, Object> response = requestSpec
                .body(requestBody)
                .retrieve()
                .body(Map.class);

        if (response == null || !response.containsKey("candidates")) {
            return null;
        }

        List<Map<String, Object>> candidates = (List<Map<String, Object>>) response.get("candidates");
        if (candidates == null || candidates.isEmpty()) {
            return null;
        }

        Map<String, Object> content = (Map<String, Object>) candidates.get(0).get("content");
        if (content == null || !content.containsKey("parts")) {
            return null;
        }

        List<Map<String, Object>> parts = (List<Map<String, Object>>) content.get("parts");
        if (parts == null || parts.isEmpty()) {
            return null;
        }

        Object text = parts.get(0).get("text");
        return text != null ? text.toString() : null;
    }

    /**
     * Configura dependências opcionais de agendamento assistido (útil em testes unitários).
     */
    void configurarDependenciasAgendamento(
            EstabelecimentoRepository estabelecimentoRepository,
            ServicoRepository servicoRepository,
            ProfissionalRepository profissionalRepository,
            AgendamentoRepository agendamentoRepository,
            AgendamentoService agendamentoService
    ) {
        this.estabelecimentoRepository = estabelecimentoRepository;
        this.servicoRepository = servicoRepository;
        this.profissionalRepository = profissionalRepository;
        this.agendamentoRepository = agendamentoRepository;
        this.agendamentoService = agendamentoService;
    }

    /**
     * Configura o serviço de WhatsApp opcional (útil em testes unitários).
     */
    void configurarWhatsappLembreteService(WhatsappLembreteService whatsappLembreteService) {
        this.whatsappLembreteService = whatsappLembreteService;
    }

    public boolean isConsultaMeusAgendamentos(String pergunta) {
        String norm = normalizarTexto(pergunta);
        return norm.contains("meus agendamentos")
                || norm.contains("meu agendamento")
                || norm.contains("meus horarios")
                || norm.contains("minha agenda")
                || norm.contains("quais agendamentos")
                || norm.contains("saber meus agendamentos")
                || norm.contains("ver meus agendamentos")
                || norm.contains("tenho algum agendamento");
    }

    private RecomendacaoIaResponseDTO montarRespostaMeusAgendamentos(String primeiroNome, String emailCliente) {
        String saudacao = (primeiroNome != null && !primeiroNome.isBlank())
                ? "Olá, " + primeiroNome + "! "
                : "Olá! ";

        if (emailCliente == null || emailCliente.isBlank()) {
            return new RecomendacaoIaResponseDTO(
                    saudacao + "Para consultar seus agendamentos e enviá-los ao seu WhatsApp, faça login na sua conta do Agenda Rosa! 🌸",
                    "Após entrar na sua conta, você pode ver e receber todos os seus agendamentos com link do mapa no WhatsApp.",
                    "Meus Agendamentos",
                    Collections.emptyList(),
                    "Assistente Rosa IA (Agendamentos)",
                    null,
                    false
            );
        }

        if (whatsappLembreteService == null) {
            return null;
        }

        List<LembreteWhatsappResponseDTO> agendamentos;
        try {
            agendamentos = whatsappLembreteService.listarLembretesDoCliente(emailCliente);
        } catch (Exception ex) {
            log.warn("⚠️ Não foi possível listar agendamentos da cliente [{}]: {}", mascararEmail(emailCliente), ex.getMessage());
            return null;
        }

        if (agendamentos == null || agendamentos.isEmpty()) {
            return new RecomendacaoIaResponseDTO(
                    saudacao + "Você ainda não possui agendamentos ativos no momento. Se quiser, posso te ajudar a encontrar um salão e marcar seu próximo horário! 🌸",
                    "Dica: Você pode pedir algo como 'Quero marcar unha às 16h no Salão da Bia'.",
                    "Meus Agendamentos",
                    Collections.emptyList(),
                    "Assistente Rosa IA (Agendamentos)",
                    null,
                    false
            );
        }

        StringBuilder sb = new StringBuilder();
        sb.append(saudacao).append("Encontrei ").append(agendamentos.size())
                .append(agendamentos.size() == 1 ? " agendamento ativo para você:\n\n" : " agendamentos ativos para você:\n\n");

        for (int i = 0; i < agendamentos.size(); i++) {
            LembreteWhatsappResponseDTO item = agendamentos.get(i);
            sb.append(i + 1).append(". ")
                    .append(item.estabelecimentoNome()).append(" — ")
                    .append(item.nomeServico())
                    .append(" (").append(item.dataAgendamento()).append(" às ").append(item.horarioInicio()).append(")\n");
        }

        sb.append("\nDeseja que eu envie cada um desses agendamentos em blocos separados para o seu WhatsApp com o link do mapa?");

        return new RecomendacaoIaResponseDTO(
                sb.toString().trim(),
                "Ao confirmar, enviaremos 1 mensagem separada no seu WhatsApp para cada agendamento já com a localização no mapa.",
                "Meus Agendamentos",
                Collections.emptyList(),
                "Assistente Rosa IA (Agendamentos)",
                null,
                true
        );
    }

    /**
     * Efetiva o agendamento após confirmação explícita da cliente na conversa com a Assistente Rosa,
     * reutilizando integralmente as regras de validação e conflito do AgendamentoService.
     */
    public AgendamentoResponseDTO confirmarAgendamentoViaIa(String emailCliente, CriarAgendamentoRequestDTO dto) {
        if (agendamentoService == null) {
            throw new IllegalStateException("Serviço de agendamento indisponível no momento.");
        }
        return agendamentoService.criarAgendamento(emailCliente, dto);
    }

    /**
     * Identifica intenção de agendamento na mensagem atual ou no contexto recente (últimos 3 turnos)
     * e monta uma proposta estruturada aguardando confirmação explícita da cliente.
     */
    private RecomendacaoIaResponseDTO tentarPrepararAgendamentoAssistido(
            String primeiroNome,
            String pergunta,
            String categoriaDetectada,
            String dicaPreAtendimento,
            String cidade,
            List<EstabelecimentoCardResponseDTO> catalogo,
            List<EstabelecimentoCardResponseDTO> recomendados,
            List<MensagemHistoricoIaDTO> historicoRecente
    ) {
        String contextoCliente = construirTextoContextoCliente(pergunta, historicoRecente);
        if (!isIntencaoDeAgendamento(pergunta, contextoCliente)) {
            return null;
        }

        String horario = extrairHorario(pergunta);
        if (horario == null) {
            horario = extrairHorario(contextoCliente);
        }

        // Busca no catálogo completo caso o filtro por categoria não tenha incluído o salão citado pelo nome
        List<EstabelecimentoCardResponseDTO> baseEstabelecimentos = catalogo;
        EstabelecimentoCardResponseDTO lojaEscolhida = encontrarEstabelecimentoMencionado(baseEstabelecimentos, contextoCliente);
        if (lojaEscolhida == null && categoriaDetectada != null) {
            List<EstabelecimentoCardResponseDTO> todasLojas = estabelecimentoService.buscarLojas(cidade, null, null, null);
            if (!todasLojas.isEmpty()) {
                baseEstabelecimentos = todasLojas;
                lojaEscolhida = encontrarEstabelecimentoMencionado(todasLojas, contextoCliente);
            }
        }

        // Se a cliente não citou um salão específico nem horário, deixa o fluxo normal recomendar salões
        if (lojaEscolhida == null && horario == null) {
            return null;
        }

        // Se informou horário mas não citou nome do salão, utiliza o melhor estabelecimento recomendado
        if (lojaEscolhida == null && !recomendados.isEmpty()) {
            lojaEscolhida = recomendados.get(0);
        }

        if (lojaEscolhida == null) {
            return null;
        }

        String saudacao = (primeiroNome != null && !primeiroNome.isBlank())
                ? primeiroNome + ", "
                : "";

        // Se citou o salão mas ainda não disse o horário, pede o horário mantendo a conversa ativa
        if (horario == null) {
            String resposta = saudacao + "encontrei o " + lojaEscolhida.nome()
                    + "! Para qual horário e dia você gostaria de agendar? (Ex.: hoje às 16:00 ou amanhã às 14:30)";
            return new RecomendacaoIaResponseDTO(
                    resposta,
                    dicaPreAtendimento,
                    categoriaDetectada != null ? categoriaDetectada : "Agendamento",
                    List.of(lojaEscolhida),
                    "Assistente Rosa IA (Agendamento Assistido)",
                    null
            );
        }

        List<ServicoDestaqueDTO> servicosLoja = obterServicosAtivosDaLoja(lojaEscolhida);
        ServicoDestaqueDTO servicoEscolhido = encontrarServicoCompativel(servicosLoja, contextoCliente, categoriaDetectada);

        // Se o salão possui vários serviços e a cliente ainda não especificou qual deseja, pergunta
        if (servicoEscolhido == null) {
            if (servicosLoja.isEmpty()) {
                return null;
            }
            String listaServicos = servicosLoja.stream()
                    .limit(4)
                    .map(s -> s.nome() + " (R$ " + String.format(Locale.forLanguageTag("pt-BR"), "%.2f", s.preco() != null ? s.preco() : 0.0) + ")")
                    .collect(Collectors.joining(", "));
            String resposta = saudacao + "encontrei o " + lojaEscolhida.nome() + " para às " + horario
                    + "! Qual serviço você gostaria de marcar? Temos: " + listaServicos + ".";
            return new RecomendacaoIaResponseDTO(
                    resposta,
                    dicaPreAtendimento,
                    categoriaDetectada != null ? categoriaDetectada : "Agendamento",
                    List.of(lojaEscolhida),
                    "Assistente Rosa IA (Agendamento Assistido)",
                    null
            );
        }

        LocalDate dataAgendamento = extrairDataExplicita(pergunta);
        if (dataAgendamento == null) {
            dataAgendamento = extrairData(contextoCliente, horario);
        }
        String dataIso = dataAgendamento.toString();
        String dataFormatadaBr = dataAgendamento.format(FORMATO_DATA_BR);
        int duracaoMinutos = (servicoEscolhido.duracaoMinutos() != null && servicoEscolhido.duracaoMinutos() > 0)
                ? servicoEscolhido.duracaoMinutos()
                : 60;

        Optional<Profissional> profissionalOpt = encontrarProfissionalDisponivel(
                lojaEscolhida.id(),
                dataIso,
                horario,
                duracaoMinutos
        );

        if (profissionalOpt.isEmpty()) {
            // Se o repositório de profissionais existe e todos estão ocupados no horário, avisa a cliente
            if (profissionalRepository != null && agendamentoRepository != null) {
                String respostaOcupado = saudacao + "no " + lojaEscolhida.nome()
                        + " não encontrei profissional disponível às " + horario + " do dia " + dataFormatadaBr
                        + ". Gostaria de tentar outro horário?";
                return new RecomendacaoIaResponseDTO(
                        respostaOcupado,
                        dicaPreAtendimento,
                        categoriaDetectada != null ? categoriaDetectada : "Agendamento",
                        List.of(lojaEscolhida),
                        "Assistente Rosa IA (Agendamento Assistido)",
                        null
                );
            }
            return null;
        }

        Profissional profissional = profissionalOpt.get();
        String precoFormatado = String.format(
                Locale.forLanguageTag("pt-BR"),
                "R$ %.2f",
                servicoEscolhido.preco() != null ? servicoEscolhido.preco() : 0.0
        );

        String mensagemConfirmacao = saudacao + "encontrei horário disponível no " + lojaEscolhida.nome()
                + " para " + servicoEscolhido.nome() + " (" + precoFormatado + ") com " + profissional.getNome()
                + " no dia " + dataFormatadaBr + " às " + horario
                + ". Posso confirmar este agendamento para você?";

        PropostaAgendamentoIaDTO proposta = new PropostaAgendamentoIaDTO(
                lojaEscolhida.id(),
                lojaEscolhida.nome(),
                servicoEscolhido.id(),
                servicoEscolhido.nome(),
                servicoEscolhido.preco(),
                duracaoMinutos,
                profissional.getId(),
                profissional.getNome(),
                dataIso,
                horario,
                "AGUARDANDO_CONFIRMACAO",
                mensagemConfirmacao
        );

        String dicaServico = gerarDicaPreAtendimentoLocal(servicoEscolhido.nome());
        return new RecomendacaoIaResponseDTO(
                mensagemConfirmacao,
                dicaServico,
                categoriaDetectada != null ? categoriaDetectada : "Agendamento",
                List.of(lojaEscolhida),
                "Assistente Rosa IA (Agendamento Assistido)",
                proposta
        );
    }

    public boolean isIntencaoDeAgendamento(String perguntaAtual, String contextoCliente) {
        String normAtual = normalizarTexto(perguntaAtual);
        if (normAtual.contains("como agendar") || normAtual.contains("como marcar")
                || normAtual.contains("passo a passo") || normAtual.contains("como funciona")) {
            return false;
        }
        String normContexto = normalizarTexto(contextoCliente);
        return contemVerboAgendamento(normAtual) || contemVerboAgendamento(normContexto);
    }

    private boolean contemVerboAgendamento(String textoNormalizado) {
        return textoNormalizado.contains("marcar")
                || textoNormalizado.contains("marca ")
                || textoNormalizado.contains("marque")
                || textoNormalizado.contains("agendar")
                || textoNormalizado.contains("agende")
                || textoNormalizado.contains("agendamento")
                || textoNormalizado.contains("reservar")
                || textoNormalizado.contains("reserva");
    }

    public String extrairHorario(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        Matcher matcher = PADRAO_HORARIO.matcher(texto);
        if (matcher.find()) {
            int hora = Integer.parseInt(matcher.group(1));
            int minuto = (matcher.group(2) != null && !matcher.group(2).isBlank())
                    ? Integer.parseInt(matcher.group(2))
                    : 0;
            if (hora >= 0 && hora <= 23 && minuto >= 0 && minuto <= 59) {
                return String.format(Locale.ROOT, "%02d:%02d", hora, minuto);
            }
        }
        return null;
    }

    private LocalDate extrairDataExplicita(String texto) {
        String norm = normalizarTexto(texto);
        LocalDate hoje = LocalDate.now();

        Matcher isoMatcher = PADRAO_DATA_ISO.matcher(norm);
        if (isoMatcher.find()) {
            try {
                return LocalDate.parse(isoMatcher.group(1));
            } catch (Exception ignored) {}
        }

        Matcher brMatcher = PADRAO_DATA_BR.matcher(norm);
        if (brMatcher.find()) {
            try {
                int dia = Integer.parseInt(brMatcher.group(1));
                int mes = Integer.parseInt(brMatcher.group(2));
                int ano = brMatcher.group(3) != null ? Integer.parseInt(brMatcher.group(3)) : hoje.getYear();
                return LocalDate.of(ano, mes, dia);
            } catch (Exception ignored) {}
        }

        if (norm.contains("depois de amanha")) {
            return hoje.plusDays(2);
        }
        if (norm.contains("amanha")) {
            return hoje.plusDays(1);
        }
        if (norm.contains("hoje")) {
            return hoje;
        }
        return null;
    }

    public LocalDate extrairData(String texto, String horarioExtraido) {
        LocalDate explicita = extrairDataExplicita(texto);
        if (explicita != null) {
            return explicita;
        }

        LocalDate hoje = LocalDate.now();
        if (horarioExtraido != null) {
            try {
                LocalTime horaDesejada = LocalTime.parse(horarioExtraido, FORMATO_HORA);
                if (horaDesejada.isAfter(LocalTime.now().plusMinutes(10))) {
                    return hoje;
                }
                return hoje.plusDays(1);
            } catch (Exception ignored) {}
        }

        return hoje.plusDays(1);
    }

    private String construirTextoContextoCliente(String perguntaAtual, List<MensagemHistoricoIaDTO> historicoRecente) {
        StringBuilder sb = new StringBuilder();
        if (historicoRecente != null) {
            for (MensagemHistoricoIaDTO item : historicoRecente) {
                if ("cliente".equals(item.remetente()) && item.texto() != null) {
                    sb.append(item.texto()).append(" ");
                }
            }
        }
        if (perguntaAtual != null) {
            sb.append(perguntaAtual);
        }
        return sb.toString().trim();
    }

    private EstabelecimentoCardResponseDTO encontrarEstabelecimentoMencionado(
            List<EstabelecimentoCardResponseDTO> lojas,
            String contextoCliente
    ) {
        if (lojas == null || lojas.isEmpty() || contextoCliente == null || contextoCliente.isBlank()) {
            return null;
        }

        String contextoNorm = normalizarTexto(contextoCliente);
        EstabelecimentoCardResponseDTO melhorLoja = null;
        int melhorPontuacao = 0;

        for (EstabelecimentoCardResponseDTO loja : lojas) {
            if (loja.nome() == null || loja.nome().isBlank()) {
                continue;
            }
            String nomeNorm = normalizarTexto(loja.nome());
            if (contextoNorm.contains(nomeNorm)) {
                return loja;
            }

            int pontos = 0;
            String[] palavrasNome = nomeNorm.replaceAll("[^a-z0-9\\s]", " ").split("\\s+");
            for (String palavra : palavrasNome) {
                if (palavra.length() >= 3 && !STOP_WORDS_SALAO.contains(palavra)
                        && contextoNorm.matches(".*\\b" + Pattern.quote(palavra) + "\\b.*")) {
                    pontos += 2;
                }
            }

            if (pontos > melhorPontuacao) {
                melhorPontuacao = pontos;
                melhorLoja = loja;
            }
        }

        return melhorPontuacao >= 2 ? melhorLoja : null;
    }

    private List<ServicoDestaqueDTO> obterServicosAtivosDaLoja(EstabelecimentoCardResponseDTO loja) {
        if (servicoRepository != null && loja.id() != null) {
            List<Servico> servicosDb = servicoRepository.findByEstabelecimentoIdAndStatus(loja.id(), "ativo");
            if (servicosDb != null && !servicosDb.isEmpty()) {
                return servicosDb.stream()
                        .map(s -> new ServicoDestaqueDTO(
                                s.getId(),
                                s.getNome(),
                                s.getPreco(),
                                s.getPrecoCentavos(),
                                s.getDuracaoMinutos()
                        ))
                        .toList();
            }
        }
        return loja.servicosDestaque() != null ? loja.servicosDestaque() : Collections.emptyList();
    }

    private ServicoDestaqueDTO encontrarServicoCompativel(
            List<ServicoDestaqueDTO> servicos,
            String contextoCliente,
            String categoriaDetectada
    ) {
        if (servicos == null || servicos.isEmpty()) {
            return null;
        }

        String contextoNorm = normalizarTexto(contextoCliente);
        String categoriaNorm = normalizarTexto(categoriaDetectada);

        for (ServicoDestaqueDTO servico : servicos) {
            String nomeNorm = normalizarTexto(servico.nome());
            if (!nomeNorm.isBlank() && contextoNorm.contains(nomeNorm)) {
                return servico;
            }
        }

        ServicoDestaqueDTO melhor = null;
        int melhorPontos = 0;
        for (ServicoDestaqueDTO servico : servicos) {
            String nomeNorm = normalizarTexto(servico.nome());
            int pontos = 0;
            for (String palavra : nomeNorm.replaceAll("[^a-z0-9\\s]", " ").split("\\s+")) {
                if (palavra.length() >= 4 && contextoNorm.contains(palavra)) {
                    pontos += 2;
                }
            }
            if (!categoriaNorm.isBlank()) {
                String catDoServico = identificarCategoriaPorTexto(servico.nome());
                if (catDoServico != null && normalizarTexto(catDoServico).equals(categoriaNorm)) {
                    pontos += 3;
                }
            }
            if (pontos > melhorPontos) {
                melhorPontos = pontos;
                melhor = servico;
            }
        }

        if (melhor != null) {
            return melhor;
        }

        return servicos.size() == 1 ? servicos.get(0) : null;
    }

    private Optional<Profissional> encontrarProfissionalDisponivel(
            Integer estabelecimentoId,
            String dataIso,
            String horarioInicio,
            int duracaoMinutos
    ) {
        if (profissionalRepository == null) {
            return Optional.empty();
        }

        List<Profissional> candidatos = Collections.emptyList();
        if (estabelecimentoRepository != null && estabelecimentoId != null) {
            Optional<Estabelecimento> estOpt = estabelecimentoRepository.findById(estabelecimentoId);
            if (estOpt.isPresent() && estOpt.get().getEmpresaId() != null) {
                candidatos = profissionalRepository.findByEmpresaIdAndAtivo(estOpt.get().getEmpresaId(), 1);
            }
        }

        if (candidatos == null || candidatos.isEmpty()) {
            candidatos = profissionalRepository.findByAtivoOrderByNomeAsc(1);
        }

        if (candidatos == null || candidatos.isEmpty()) {
            return Optional.empty();
        }

        LocalTime inicio = LocalTime.parse(horarioInicio, FORMATO_HORA);
        String horarioFim = inicio.plusMinutes(duracaoMinutos).format(FORMATO_HORA);

        for (Profissional prof : candidatos) {
            if (agendamentoRepository == null) {
                return Optional.of(prof);
            }
            List<Agendamento> conflitos = agendamentoRepository.buscarConflitos(
                    prof.getId(),
                    dataIso,
                    horarioInicio,
                    horarioFim
            );
            if (conflitos == null || conflitos.isEmpty()) {
                return Optional.of(prof);
            }
        }

        return Optional.empty();
    }

    private String mascararEmail(String email) {
        if (email == null || email.isBlank() || !email.contains("@")) {
            return "***";
        }
        int at = email.indexOf('@');
        String prefixo = at <= 2 ? email.substring(0, 1) : email.substring(0, 2);
        return prefixo + "***" + email.substring(at);
    }

    private String normalizarTexto(String valor) {
        if (valor == null || valor.isBlank()) {
            return "";
        }
        String semAcento = Normalizer.normalize(valor, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        return semAcento.toLowerCase(Locale.ROOT).trim();
    }
}
