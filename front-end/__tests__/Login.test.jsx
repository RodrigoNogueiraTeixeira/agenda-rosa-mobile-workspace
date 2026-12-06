import React from 'react';
import { Alert } from 'react-native';
import { render, screen, fireEvent, waitFor } from '@testing-library/react-native';
import Login from '../src/pages/login';
import { authService } from '../src/services/auth-service';
import { request } from '../src/services/api';
import { authStorage } from '../src/services/auth-storage';

jest.mock('@expo/vector-icons', () => ({
  Feather: 'Feather',
  MaterialCommunityIcons: 'MaterialCommunityIcons',
}));

jest.mock('../src/services/api', () => ({
  request: jest.fn(),
}));

jest.mock('../src/services/auth-storage', () => ({
  authStorage: {
    saveSession: jest.fn(),
    clearSession: jest.fn(),
    getToken: jest.fn(),
  },
}));

describe('Tela de Login e Validação Estrita de Senha (SCRUM-15)', () => {
  jest.setTimeout(20000);

  beforeEach(() => {
    jest.clearAllMocks();
    jest.spyOn(Alert, 'alert').mockImplementation(() => {});
  });

  it('bloqueia login com senha incorreta (401) e exibe alerta visual de erro sem entrar na conta', async () => {
    const onLoginSuccess = jest.fn();
    const erro401 = new Error('E-mail ou senha incorretos.');
    erro401.status = 401;
    request.mockRejectedValueOnce(erro401);

    await render(<Login onLoginSuccess={onLoginSuccess} />);

    await fireEvent.changeText(
      screen.getByPlaceholderText('Digite seu email ou usuário'),
      'cliente@agendarosa.com'
    );
    await fireEvent.changeText(
      screen.getByPlaceholderText('Digite sua senha'),
      'senhaErrada123'
    );
    await fireEvent.press(screen.getByText('Entrar'));

    await waitFor(() => {
      expect(screen.getByText('E-mail ou senha incorretos.')).toBeTruthy();
    });

    expect(authStorage.saveSession).not.toHaveBeenCalled();
    expect(onLoginSuccess).not.toHaveBeenCalled();
  });

  it('nunca cria sessão local falsa caso ocorra falha de rede ou timeout no servidor', async () => {
    const onLoginSuccess = jest.fn();
    request.mockRejectedValueOnce(
      new Error('Falha de conexão com o servidor. Verifique sua conexão com a internet ou tente novamente.')
    );

    await render(<Login onLoginSuccess={onLoginSuccess} />);

    await fireEvent.changeText(
      screen.getByPlaceholderText('Digite seu email ou usuário'),
      'cliente@agendarosa.com'
    );
    await fireEvent.changeText(
      screen.getByPlaceholderText('Digite sua senha'),
      'qualquerSenha'
    );
    await fireEvent.press(screen.getByText('Entrar'));

    await waitFor(() => {
      expect(
        screen.getByText(/Falha de conexão com o servidor/i)
      ).toBeTruthy();
    });

    expect(authStorage.saveSession).not.toHaveBeenCalled();
    expect(onLoginSuccess).not.toHaveBeenCalled();
  });

  it('autentica com sucesso somente quando a API valida a senha e retorna token JWT válido', async () => {
    const onLoginSuccess = jest.fn();
    request.mockResolvedValueOnce({
      token: 'jwt-real-do-backend',
      nome: 'Maria Clara',
      email: 'maria@agendarosa.com',
    });

    // Simula clique no botão Continuar do Alert nativo
    Alert.alert.mockImplementation((titulo, msg, botoes) => {
      if (Array.isArray(botoes) && botoes[0]?.onPress) {
        botoes[0].onPress();
      }
    });

    await render(<Login onLoginSuccess={onLoginSuccess} />);

    await fireEvent.changeText(
      screen.getByPlaceholderText('Digite seu email ou usuário'),
      'Maria@AgendaRosa.com'
    );
    await fireEvent.changeText(
      screen.getByPlaceholderText('Digite sua senha'),
      'SenhaValida123'
    );
    await fireEvent.press(screen.getByText('Entrar'));

    await waitFor(() => {
      expect(authStorage.saveSession).toHaveBeenCalledWith(
        'jwt-real-do-backend',
        {
          nome: 'Maria Clara',
          email: 'maria@agendarosa.com',
        }
      );
    });

    expect(onLoginSuccess).toHaveBeenCalledWith(
      expect.objectContaining({
        token: 'jwt-real-do-backend',
        email: 'maria@agendarosa.com',
      })
    );
  });
});
