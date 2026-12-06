package com.agendarosa.controller;

import com.agendarosa.dto.DisponibilidadeDiaResponseDTO;
import com.agendarosa.dto.EstabelecimentoCardResponseDTO;
import com.agendarosa.dto.ProfissionalResponseDTO;
import com.agendarosa.dto.ServicoDestaqueDTO;
import com.agendarosa.service.DisponibilidadeService;
import com.agendarosa.service.EstabelecimentoService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Controller REST público para a tela inicial (Home) do cliente no aplicativo móvel.
 * Fornece endpoints de busca de lojas, filtros por localização/tipo e listagens para comboboxes.
 */
@RestController
@RequestMapping("/api/v1/estabelecimentos")
public class EstabelecimentoController {

    private final EstabelecimentoService estabelecimentoService;
    private final DisponibilidadeService disponibilidadeService;

    public EstabelecimentoController(EstabelecimentoService estabelecimentoService) {
        this(estabelecimentoService, null);
    }

    @Autowired
    public EstabelecimentoController(
            EstabelecimentoService estabelecimentoService,
            @Autowired(required = false) DisponibilidadeService disponibilidadeService
    ) {
        this.estabelecimentoService = estabelecimentoService;
        this.disponibilidadeService = disponibilidadeService;
    }

    /**
     * Endpoint principal de busca de estabelecimentos para a Home.
     * Suporta filtros opcionais combináveis via query params:
     * Exemplo: GET /api/v1/estabelecimentos?cidade=São Paulo&bairro=Moema&tipoServico=Unhas&nome=Boutique
     */
    @GetMapping
    public ResponseEntity<List<EstabelecimentoCardResponseDTO>> buscarLojas(
            @RequestParam(required = false) String cidade,
            @RequestParam(required = false) String bairro,
            @RequestParam(required = false) String nome,
            @RequestParam(required = false) String tipoServico
    ) {
        List<EstabelecimentoCardResponseDTO> lojas = estabelecimentoService.buscarLojas(cidade, bairro, nome, tipoServico);
        return ResponseEntity.ok(lojas);
    }

    /**
     * Retorna a lista de tipos de serviços cadastrados para alimentar o combobox do app.
     * Exemplo: GET /api/v1/estabelecimentos/tipos
     */
    @GetMapping("/tipos")
    public ResponseEntity<List<String>> listarTipos() {
        List<String> tipos = estabelecimentoService.listarTiposServicos();
        return ResponseEntity.ok(tipos);
    }

    /**
     * Retorna a lista única de cidades com estabelecimentos cadastrados.
     * Exemplo: GET /api/v1/estabelecimentos/cidades
     */
    @GetMapping("/cidades")
    public ResponseEntity<List<String>> listarCidades() {
        List<String> cidades = estabelecimentoService.listarCidades();
        return ResponseEntity.ok(cidades);
    }

    /**
     * Retorna a lista de bairros disponíveis para a cidade selecionada.
     * Exemplo: GET /api/v1/estabelecimentos/bairros?cidade=São Paulo
     */
    @GetMapping("/bairros")
    public ResponseEntity<List<String>> listarBairros(@RequestParam String cidade) {
        List<String> bairros = estabelecimentoService.listarBairrosPorCidade(cidade);
        return ResponseEntity.ok(bairros);
    }

    /**
     * Retorna a lista de profissionais ativos (opcionalmente filtrados por estabelecimentoId).
     * Exemplo: GET /api/v1/estabelecimentos/profissionais?estabelecimentoId=1
     */
    @GetMapping("/profissionais")
    public ResponseEntity<List<ProfissionalResponseDTO>> listarProfissionais(
            @RequestParam(required = false) Integer estabelecimentoId
    ) {
        List<ProfissionalResponseDTO> profissionais = estabelecimentoService.listarProfissionaisAtivos(estabelecimentoId);
        return ResponseEntity.ok(profissionais);
    }

    /**
     * Retorna os detalhes de um estabelecimento específico por ID.
     * Exemplo: GET /api/v1/estabelecimentos/1
     */
    @GetMapping("/{id}")
    public ResponseEntity<EstabelecimentoCardResponseDTO> buscarPorId(@PathVariable Integer id) {
        EstabelecimentoCardResponseDTO loja = estabelecimentoService.buscarPorId(id);
        return ResponseEntity.ok(loja);
    }

    /**
     * Retorna a lista de profissionais ativos vinculados ao estabelecimento informado.
     * Exemplo: GET /api/v1/estabelecimentos/1/profissionais
     */
    @GetMapping("/{id}/profissionais")
    public ResponseEntity<List<ProfissionalResponseDTO>> listarProfissionaisPorEstabelecimento(
            @PathVariable Integer id
    ) {
        List<ProfissionalResponseDTO> profissionais = estabelecimentoService.listarProfissionaisPorEstabelecimento(id);
        return ResponseEntity.ok(profissionais);
    }

    /**
     * Retorna a lista de serviços ativos vinculados ao estabelecimento informado.
     * Exemplo: GET /api/v1/estabelecimentos/1/servicos
     */
    @GetMapping("/{id}/servicos")
    public ResponseEntity<List<ServicoDestaqueDTO>> listarServicosPorEstabelecimento(
            @PathVariable Integer id
    ) {
        List<ServicoDestaqueDTO> servicos = estabelecimentoService.listarServicosPorEstabelecimento(id);
        return ResponseEntity.ok(servicos);
    }

    /**
     * Retorna a grade de horários disponíveis/ocupados/bloqueados para um estabelecimento em uma data.
     * Exemplo: GET /api/v1/estabelecimentos/1/horarios-disponiveis?data=2026-12-06&profissionalId=13&servicoId=19
     */
    @GetMapping("/{id}/horarios-disponiveis")
    public ResponseEntity<DisponibilidadeDiaResponseDTO> consultarHorariosDisponiveis(
            @PathVariable Integer id,
            @RequestParam String data,
            @RequestParam(required = false) Integer profissionalId,
            @RequestParam(required = false) Integer servicoId,
            @RequestParam(required = false) Integer duracaoMinutos
    ) {
        if (disponibilidadeService == null) {
            throw new IllegalStateException("Serviço de disponibilidade indisponível.");
        }
        DisponibilidadeDiaResponseDTO disponibilidade = disponibilidadeService.consultarDisponibilidade(
                id, data, profissionalId, servicoId, duracaoMinutos
        );
        return ResponseEntity.ok(disponibilidade);
    }
}
