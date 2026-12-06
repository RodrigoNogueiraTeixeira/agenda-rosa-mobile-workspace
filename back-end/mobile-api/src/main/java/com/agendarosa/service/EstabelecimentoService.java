package com.agendarosa.service;

import com.agendarosa.dto.EstabelecimentoCardResponseDTO;
import com.agendarosa.dto.ProfissionalResponseDTO;
import com.agendarosa.dto.ServicoDestaqueDTO;
import com.agendarosa.model.Estabelecimento;
import com.agendarosa.model.EstabelecimentoTipo;
import com.agendarosa.model.HorarioFuncionamento;
import com.agendarosa.model.Profissional;
import com.agendarosa.model.Servico;
import com.agendarosa.repository.EstabelecimentoRepository;
import com.agendarosa.repository.EstabelecimentoTipoRepository;
import com.agendarosa.repository.HorarioFuncionamentoRepository;
import com.agendarosa.repository.ProfissionalRepository;
import com.agendarosa.repository.ServicoRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Serviço responsável pelas regras de busca, filtragem e montagem dos cards de estabelecimentos da Home.
 */
@Service
public class EstabelecimentoService {

    private static final ZoneId ZONA_BRASIL = ZoneId.of("America/Sao_Paulo");

    private final EstabelecimentoRepository estabelecimentoRepository;
    private final EstabelecimentoTipoRepository estabelecimentoTipoRepository;
    private final ServicoRepository servicoRepository;
    private final ProfissionalRepository profissionalRepository;
    private final HorarioFuncionamentoRepository horarioFuncionamentoRepository;

    public EstabelecimentoService(EstabelecimentoRepository estabelecimentoRepository,
                                  EstabelecimentoTipoRepository estabelecimentoTipoRepository,
                                  ServicoRepository servicoRepository) {
        this(estabelecimentoRepository, estabelecimentoTipoRepository, servicoRepository, null, null);
    }

    public EstabelecimentoService(EstabelecimentoRepository estabelecimentoRepository,
                                  EstabelecimentoTipoRepository estabelecimentoTipoRepository,
                                  ServicoRepository servicoRepository,
                                  ProfissionalRepository profissionalRepository) {
        this(estabelecimentoRepository, estabelecimentoTipoRepository, servicoRepository, profissionalRepository, null);
    }

    @Autowired
    public EstabelecimentoService(EstabelecimentoRepository estabelecimentoRepository,
                                  EstabelecimentoTipoRepository estabelecimentoTipoRepository,
                                  ServicoRepository servicoRepository,
                                  @Autowired(required = false) ProfissionalRepository profissionalRepository,
                                  @Autowired(required = false) HorarioFuncionamentoRepository horarioFuncionamentoRepository) {
        this.estabelecimentoRepository = estabelecimentoRepository;
        this.estabelecimentoTipoRepository = estabelecimentoTipoRepository;
        this.servicoRepository = servicoRepository;
        this.profissionalRepository = profissionalRepository;
        this.horarioFuncionamentoRepository = horarioFuncionamentoRepository;
    }

    /**
     * Busca os estabelecimentos aplicando os filtros opcionais (cidade, bairro, nome e tipo de serviço).
     * Se nenhum filtro for informado, busca todos os estabelecimentos diretamente por ordem alfabética.
     */
    @Transactional(readOnly = true)
    public List<EstabelecimentoCardResponseDTO> buscarLojas(String cidade, String bairro, String nome, String tipoServico) {
        String cidadeFiltro = normalizar(cidade);
        String bairroFiltro = normalizar(bairro);
        String nomeFiltro = normalizar(nome);
        String tipoFiltro = normalizar(tipoServico);

        List<Estabelecimento> estabelecimentos;

        // Se nenhum filtro foi passado, faz busca direta e rápida na Home sem WHERE dinâmico
        if (cidadeFiltro == null && bairroFiltro == null && nomeFiltro == null && tipoFiltro == null) {
            estabelecimentos = estabelecimentoRepository.findAllByOrderByNomeAsc();
        } else {
            estabelecimentos = estabelecimentoRepository.buscarComFiltros(
                    cidadeFiltro, bairroFiltro, nomeFiltro, tipoFiltro
            );
        }

        if (estabelecimentos.isEmpty()) {
            return Collections.emptyList();
        }

        List<Integer> ids = estabelecimentos.stream()
                .map(Estabelecimento::getId)
                .toList();

        // Busca em lote todos os tipos das lojas retornadas
        Map<Integer, List<String>> tiposPorLoja = estabelecimentoTipoRepository
                .findByEstabelecimentoIdIn(ids)
                .stream()
                .collect(Collectors.groupingBy(
                        EstabelecimentoTipo::getEstabelecimentoId,
                        Collectors.mapping(EstabelecimentoTipo::getTipo, Collectors.toList())
                ));

        // Busca em lote todos os serviços ativos das lojas retornadas
        Map<Integer, List<Servico>> servicosPorLoja = servicoRepository
                .findByEstabelecimentoIdInAndStatus(ids, "ativo")
                .stream()
                .collect(Collectors.groupingBy(Servico::getEstabelecimentoId));

        // Busca em lote os horários de funcionamento cadastrados na gestão web
        Map<Integer, List<HorarioFuncionamento>> horariosPorEmpresa = Collections.emptyMap();
        if (horarioFuncionamentoRepository != null) {
            List<Integer> empresaIds = estabelecimentos.stream()
                    .map(e -> e.getEmpresaId() != null ? e.getEmpresaId() : e.getId())
                    .filter(id -> id != null)
                    .distinct()
                    .toList();
            if (!empresaIds.isEmpty()) {
                horariosPorEmpresa = horarioFuncionamentoRepository.findByEmpresaIdIn(empresaIds)
                        .stream()
                        .collect(Collectors.groupingBy(HorarioFuncionamento::getEmpresaId));
            }
        }

        final Map<Integer, List<HorarioFuncionamento>> horariosMapa = horariosPorEmpresa;

        // Monta os DTOs enriquecidos com até 3 serviços em destaque cada e o horário real de hoje
        return estabelecimentos.stream().map(e -> {
            List<String> tipos = tiposPorLoja.getOrDefault(e.getId(), Collections.emptyList());

            List<ServicoDestaqueDTO> servicosDestaque = servicosPorLoja.getOrDefault(e.getId(), Collections.emptyList())
                    .stream()
                    .limit(3)
                    .map(s -> new ServicoDestaqueDTO(
                            s.getId(),
                            s.getNome(),
                            s.getPreco(),
                            s.getPrecoCentavos(),
                            s.getDuracaoMinutos()
                    ))
                    .toList();

            Integer empresaIdAlvo = e.getEmpresaId() != null ? e.getEmpresaId() : e.getId();
            String horarioHoje = montarResumoHorarioHoje(horariosMapa.get(empresaIdAlvo));

            return new EstabelecimentoCardResponseDTO(
                    e.getId(),
                    e.getNome(),
                    e.getCidade(),
                    e.getBairro(),
                    e.getEndereco(),
                    e.getCep(),
                    e.getLogoUrl(),
                    e.getLatitude(),
                    e.getLongitude(),
                    tipos,
                    servicosDestaque,
                    horarioHoje
            );
        }).toList();
    }

    /**
     * Retorna a lista de tipos de serviços para alimentar o combobox do app.
     */
    @Transactional(readOnly = true)
    public List<String> listarTiposServicos() {
        return estabelecimentoTipoRepository.findDistinctTipos();
    }

    /**
     * Retorna a lista de cidades com estabelecimentos cadastrados.
     */
    @Transactional(readOnly = true)
    public List<String> listarCidades() {
        return estabelecimentoRepository.findDistinctCidades();
    }

    /**
     * Retorna a lista de bairros disponíveis para uma determinada cidade.
     */
    @Transactional(readOnly = true)
    public List<String> listarBairrosPorCidade(String cidade) {
        if (cidade == null || cidade.isBlank()) {
            return Collections.emptyList();
        }
        return estabelecimentoRepository.findDistinctBairrosPorCidade(cidade.trim());
    }

    /**
     * Retorna os detalhes de um estabelecimento por ID.
     */
    @Transactional(readOnly = true)
    public EstabelecimentoCardResponseDTO buscarPorId(Integer id) {
        Estabelecimento e = estabelecimentoRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Estabelecimento não encontrado com o ID: " + id));

        List<String> tipos = estabelecimentoTipoRepository.findByEstabelecimentoId(e.getId())
                .stream()
                .map(EstabelecimentoTipo::getTipo)
                .toList();

        List<ServicoDestaqueDTO> servicosDestaque = servicoRepository.findByEstabelecimentoIdAndStatus(e.getId(), "ativo")
                .stream()
                .map(s -> new ServicoDestaqueDTO(
                        s.getId(),
                        s.getNome(),
                        s.getPreco(),
                        s.getPrecoCentavos(),
                        s.getDuracaoMinutos()
                ))
                .toList();

        String horarioHoje = null;
        if (horarioFuncionamentoRepository != null) {
            Integer empresaIdAlvo = e.getEmpresaId() != null ? e.getEmpresaId() : e.getId();
            if (empresaIdAlvo != null) {
                horarioHoje = montarResumoHorarioHoje(horarioFuncionamentoRepository.findByEmpresaId(empresaIdAlvo));
            }
        }

        return new EstabelecimentoCardResponseDTO(
                e.getId(),
                e.getNome(),
                e.getCidade(),
                e.getBairro(),
                e.getEndereco(),
                e.getCep(),
                e.getLogoUrl(),
                e.getLatitude(),
                e.getLongitude(),
                tipos,
                servicosDestaque,
                horarioHoje
        );
    }

    /**
     * Lista todos os serviços ativos de um estabelecimento específico por ID.
     */
    @Transactional(readOnly = true)
    public List<ServicoDestaqueDTO> listarServicosPorEstabelecimento(Integer id) {
        Estabelecimento e = estabelecimentoRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Estabelecimento não encontrado com o ID: " + id));

        return servicoRepository.findByEstabelecimentoIdAndStatus(e.getId(), "ativo")
                .stream()
                .map(s -> new ServicoDestaqueDTO(
                        s.getId(),
                        s.getNome(),
                        s.getPreco(),
                        s.getPrecoCentavos(),
                        s.getDuracaoMinutos()
                ))
                .toList();
    }

    /**
     * Lista os profissionais ativos vinculados exclusivamente ao estabelecimento/empresa informada.
     * Nunca mistura profissionais de outras empresas como fallback.
     */
    @Transactional(readOnly = true)
    public List<ProfissionalResponseDTO> listarProfissionaisPorEstabelecimento(Integer estabelecimentoId) {
        Estabelecimento e = estabelecimentoRepository.findById(estabelecimentoId)
                .orElseThrow(() -> new IllegalArgumentException("Estabelecimento não encontrado com o ID: " + estabelecimentoId));

        if (profissionalRepository == null) {
            return Collections.emptyList();
        }

        Integer empresaIdAlvo = e.getEmpresaId() != null ? e.getEmpresaId() : e.getId();
        if (empresaIdAlvo == null) {
            return Collections.emptyList();
        }

        List<Profissional> profissionais = profissionalRepository.findByEmpresaIdAndAtivo(empresaIdAlvo, 1);

        return profissionais.stream()
                .map(this::toProfissionalDTO)
                .toList();
    }

    /**
     * Lista os profissionais ativos (filtrando por estabelecimento se informado, ou todos os ativos).
     */
    @Transactional(readOnly = true)
    public List<ProfissionalResponseDTO> listarProfissionaisAtivos(Integer estabelecimentoId) {
        if (estabelecimentoId != null) {
            return listarProfissionaisPorEstabelecimento(estabelecimentoId);
        }
        if (profissionalRepository == null) {
            return Collections.emptyList();
        }
        return profissionalRepository.findByAtivoOrderByNomeAsc(1)
                .stream()
                .map(this::toProfissionalDTO)
                .toList();
    }

    private ProfissionalResponseDTO toProfissionalDTO(Profissional p) {
        return new ProfissionalResponseDTO(
                p.getId(),
                p.getEmpresaId(),
                p.getNome(),
                p.getEspecialidade(),
                p.getTelefone(),
                p.getEmail()
        );
    }

    /**
     * Resume o status de funcionamento real da loja para o dia de hoje (fuso de Brasília).
     * Retorna null se a loja ainda não configurou a tabela horarios_funcionamento.
     */
    private String montarResumoHorarioHoje(List<HorarioFuncionamento> horariosLoja) {
        if (horariosLoja == null || horariosLoja.isEmpty()) {
            return null;
        }
        LocalDate hoje = LocalDate.now(ZONA_BRASIL);
        int valorIso = hoje.getDayOfWeek().getValue();
        int diaSemana = valorIso == 7 ? 0 : valorIso;

        Optional<HorarioFuncionamento> horarioHojeOpt = horariosLoja.stream()
                .filter(h -> h.getDiaSemana() != null && h.getDiaSemana() == diaSemana)
                .findFirst();

        if (horarioHojeOpt.isEmpty() || horarioHojeOpt.get().getAbre() == null || horarioHojeOpt.get().getAbre() == 0) {
            return "Fechado hoje";
        }

        String fechamento = horarioHojeOpt.get().getHorarioFechamento();
        if (fechamento != null && !fechamento.isBlank()) {
            String limpo = fechamento.trim();
            if (limpo.length() > 5 && limpo.indexOf(':') > 0) {
                limpo = limpo.substring(0, 5);
            }
            return "Aberto hoje\naté " + limpo;
        }
        return "Aberto hoje";
    }

    private String normalizar(String valor) {
        return (valor != null && !valor.isBlank()) ? valor.trim() : null;
    }
}
