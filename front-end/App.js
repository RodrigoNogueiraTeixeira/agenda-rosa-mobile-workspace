import React, { useState, useEffect } from 'react';
import { Platform } from 'react-native';
import { StatusBar } from 'expo-status-bar';
import Login from './src/pages/login';
import EsqueciSenha from './src/pages/esqueci-senha';
import Cadastro from './src/pages/cadastro';
import VitrineLojas from './src/pages/vitrine-lojas';
import Agendamento from './src/pages/agendamento';
import { authService } from './src/services/auth-service';
import { agendamentoService } from './src/services/agendamento-service';

// COMPONENTE RAIZ DA APLICAÇÃO: Controla qual tela é exibida no momento e a sessão do usuário
export default function App() {
  // Tela inicial é 'home' (Vitrine de Lojas pública). Ao tentar agendar, solicita Login ou Cadastro.
  const [currentScreen, setCurrentScreen] = useState('home');
  // Estado que guarda os dados do usuário autenticado após o login/cadastro
  const [currentUser, setCurrentUser] = useState(null);
  // Estado que guarda a loja escolhida quando o cliente clica em "Agendar"
  const [lojaSelecionada, setLojaSelecionada] = useState(null);

  // Define idioma pt-BR e desativa o Google Tradutor automático no navegador Web
  // para impedir traduções indevidas de rótulos ("Início", "Relevância") e quebras de layout
  useEffect(() => {
    if (Platform.OS === 'web' && typeof document !== 'undefined') {
      document.documentElement.lang = 'pt-BR';
      document.documentElement.setAttribute('translate', 'no');
      document.documentElement.classList.add('notranslate');

      if (!document.querySelector('meta[name="google"][content="notranslate"]')) {
        const meta = document.createElement('meta');
        meta.name = 'google';
        meta.content = 'notranslate';
        document.head.appendChild(meta);
      }
    }
  }, []);

  // FUNÇÃO: Encerra a sessão do usuário, limpa o token JWT e permanece na Home deslogado
  async function handleLogout() {
    await authService.logout();
    agendamentoService.limparAgendamentosLocais();
    setCurrentUser(null);
    setLojaSelecionada(null);
    setCurrentScreen('home');
  }

  // FUNÇÃO: Executada após login ou cadastro com sucesso para salvar o usuário e direcioná-lo para a tela 'home'
  function handleLoginSuccess(user) {
    agendamentoService.limparAgendamentosLocais();
    setCurrentUser(user);
    setCurrentScreen('home');
  }

  // FUNÇÃO: Abre a tela de Agendamento para a loja escolhida na Vitrine
  function handleAbrirAgendamento(loja) {
    setLojaSelecionada(loja);
    setCurrentScreen('agendamento');
  }

  // RENDERIZAÇÃO CONDICIONAL DAS TELAS CONFORME O ESTADO `currentScreen`
  return (
    <>
      <StatusBar style="dark" />

      {/* TELA 1: Esqueci a Senha */}
      {currentScreen === 'esqueci-senha' && (
        <EsqueciSenha onVoltarParaLogin={() => setCurrentScreen('login')} />
      )}

      {/* TELA 2: Cadastro */}
      {currentScreen === 'cadastro' && (
        <Cadastro
          onVoltarParaLogin={() => setCurrentScreen('login')}
          onCadastroSuccess={handleLoginSuccess}
        />
      )}

      {/* TELA 3: Login */}
      {currentScreen === 'login' && (
        <Login
          onNavigateToEsqueciSenha={() => setCurrentScreen('esqueci-senha')}
          onNavigateToCadastro={() => setCurrentScreen('cadastro')}
          onVoltarParaHome={() => setCurrentScreen('home')}
          onLoginSuccess={handleLoginSuccess}
        />
      )}

      {/* TELA 4: Home (Vitrine Principal de Estabelecimentos) */}
      {currentScreen === 'home' && (
        <VitrineLojas
          currentUser={currentUser}
          onAtualizarUsuario={setCurrentUser}
          onNavigateToLogin={() => setCurrentScreen('login')}
          onNavigateToCadastro={() => setCurrentScreen('cadastro')}
          onLogout={handleLogout}
          onSelecionarLojaAgendamento={handleAbrirAgendamento}
        />
      )}

      {/* TELA 5: Agendamento (Seleção de Serviços, Profissional, Data/Hora e Mapa) */}
      {currentScreen === 'agendamento' && (
        <Agendamento
          loja={lojaSelecionada}
          onVoltar={() => setCurrentScreen('home')}
          onAgendamentoConcluido={() => setCurrentScreen('home')}
        />
      )}
    </>
  );
}
