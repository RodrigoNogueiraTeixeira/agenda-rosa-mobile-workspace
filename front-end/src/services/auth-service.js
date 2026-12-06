import { request } from './api';
import { authStorage } from './auth-storage';
import { somenteNumeros } from '../utils/validators';

/**
 * Serviços de Autenticação, Cadastro e Recuperação de Senha integrados à API Spring Boot.
 */
export const authService = {
  /**
   * Cadastra um novo cliente na API e inicia a sessão com o token JWT retornado.
   * Retorna { token, tipo, nome, email }
   */
  async cadastrar({ nome, email, senha, telefone, cidade = null, bairro = null }) {
    const telefoneLimpo = somenteNumeros(telefone);

    const data = await request('/auth/cadastro', {
      method: 'POST',
      body: JSON.stringify({
        nome: nome.trim(),
        email: email.trim().toLowerCase(),
        senha,
        telefone: telefoneLimpo || null,
        cidade,
        bairro,
      }),
    });

    if (!data || !data.token) {
      throw new Error('Não foi possível validar o cadastro no servidor. Tente novamente.');
    }

    await authStorage.saveSession(data.token, {
      nome: data.nome,
      email: data.email,
    });

    return data;
  },

  /**
   * Autentica o cliente com e-mail e senha validando obrigatoriamente na API.
   * Retorna { token, tipo, nome, email } e salva na sessão apenas com JWT válido.
   */
  async login(email, senha) {
    const data = await request('/auth/login', {
      method: 'POST',
      body: JSON.stringify({
        email: email.trim().toLowerCase(),
        senha,
      }),
    });

    if (!data || !data.token) {
      throw new Error('E-mail ou senha incorretos.');
    }

    await authStorage.saveSession(data.token, {
      nome: data.nome,
      email: data.email,
    });

    return data;
  },

  /**
   * Solicita o envio de código de 6 dígitos via Brevo para o e-mail informado.
   * Retorna { mensagem }
   */
  async solicitarRecuperacaoSenha(email) {
    return await request('/auth/esqueci-senha', {
      method: 'POST',
      body: JSON.stringify({ email: email.trim() }),
    });
  },

  /**
   * Redefine a senha do cliente enviando o código de 6 dígitos e a nova senha.
   * Retorna { mensagem }
   */
  async redefinirSenha(email, codigo, novaSenha) {
    return await request('/auth/redefinir-senha', {
      method: 'POST',
      body: JSON.stringify({
        email: email.trim(),
        codigo: codigo.trim(),
        novaSenha,
      }),
    });
  },

  /**
   * Busca o perfil do cliente autenticado (validação do token JWT).
   */
  async getPerfilMe() {
    return await request('/clientes/me', {
      method: 'GET',
    });
  },

  /**
   * Atualiza os dados cadastrais do cliente autenticado no banco via API e atualiza a sessão local.
   * Propaga erros reais caso a gravação no servidor falhe.
   */
  async atualizarPerfilMe({ nome, email, telefone, cidade, bairro }) {
    const telefoneLimpo = somenteNumeros(telefone || '');
    const payload = {
      nome: String(nome || '').trim(),
      telefone: telefoneLimpo || '',
      cidade: String(cidade || '').trim(),
      bairro: String(bairro || '').trim(),
    };

    const resposta = await request('/clientes/me', {
      method: 'PUT',
      body: JSON.stringify(payload),
    });

    const usuarioAtualizado = {
      ...payload,
      email: String(email || '').trim().toLowerCase(),
      ...(resposta || {}),
    };

    const tokenAtual = await authStorage.getToken();
    if (tokenAtual) {
      await authStorage.saveSession(tokenAtual, usuarioAtualizado);
    }

    return usuarioAtualizado;
  },

  /**
   * Encerra a sessão do usuário.
   */
  async logout() {
    await authStorage.clearSession();
  },
};
