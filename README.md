# Agenda Rosa Mobile

Aplicativo mobile e API REST para **descoberta de salões de beleza e clínicas de estética**, **agendamento inteligente de serviços**, **pagamento via Pix com estorno automático**, **assistente virtual com IA** e **lembretes automáticos via WhatsApp**.

O projeto faz parte do ecossistema **Agenda Rosa**, integrando-se em tempo real ao banco compartilhado com a plataforma Web de gestão dos estabelecimentos.

---

## Sumário

- [Visão Geral e Proposta de Valor](#-visão-geral-e-proposta-de-valor)
- [Principais Funcionalidades](#-principais-funcionalidades)
- [Arquitetura do Sistema](#-arquitetura-do-sistema)
- [Tecnologias Utilizadas](#-tecnologias-utilizadas)
- [Estrutura do Repositório](#-estrutura-do-repositório)
- [Endpoints da API](#-endpoints-da-api)
- [Variáveis de Ambiente](#-variáveis-de-ambiente)
- [Como Executar Localmente](#-como-executar-localmente)
- [Testes Automatizados](#-testes-automatizados)
- [Deploy e Distribuição](#-deploy-e-distribuição)

---

## 💡 Visão Geral e Proposta de Valor

Salões de beleza e clínicas de estética enfrentam três gargalos recorrentes: agendamentos manuais sujeitos a choques de horário, altas taxas de faltas (*no-show*) sem pagamento antecipado e falta de visibilidade sobre horários reais disponíveis.

O **Agenda Rosa Mobile** resolve essas dores conectando clientes e estabelecimentos em um único fluxo:

- **Para o Cliente:** busca salões por localização e categoria, visualiza horários livres reais conforme a duração total dos serviços escolhidos, paga via Pix no próprio app e acompanha rota no mapa, avaliações e histórico.
- **Para o Estabelecimento:** horários de funcionamento, intervalos, bloqueios pontuais, profissionais e agendamentos configurados na plataforma Web refletem imediatamente no aplicativo mobile, reduzindo erros operacionais e faltas.

---

## Principais Funcionalidades

- **Vitrine de Estabelecimentos:** busca combinável por cidade, bairro, nome e categoria de serviço, exibindo serviços em destaque e status real de funcionamento do dia.
- **Agendamento Inteligente com Validação de Duração:**
  - Seleção de múltiplos serviços com cálculo automático da duração total e encadeamento sequencial de horários.
  - Grade real integrada às tabelas compartilhadas (`horarios_funcionamento`, `bloqueios_horarios` e `agendamentos`), destacando horários indisponíveis por **Ocupado**, **Intervalo**, **Bloqueado**, **Fechamento** ou **Encerrado**.
  - Validação atômica em lote (`POST /api/v1/agendamentos/validar-lote`) antes do enfileiramento, evitando reservas parciais.
  - Controle de concorrência com **RabbitMQ** (`prefetch = 1`) e fuso horário padronizado em `America/Sao_Paulo`.
- **Checkout Pix e Estorno Automático (Mercado Pago):**
  - Geração de QR Code e código *Pix Copia e Cola*.
  - Confirmação automática via webhook (`POST /api/v1/pagamentos/webhook`).
  - Cancelamento de agendamento pago com disparo de reembolso automático.
- **Assistente Virtual Rosa IA (Google Gemini):**
  - Botão flutuante de chat (`AssistenteRosaFAB`) e busca assistida com memória recente de conversa, recomendações personalizadas por proximidade/avaliações e confirmação de agendamento pelo chat.
- **Lembretes via WhatsApp:**
  - Worker agendado (`@Scheduled`) para lembretes de **véspera (1 dia antes)** e **pré-atendimento (1h30 antes)** com link direto de GPS (Google Maps), além de envio sob demanda via Meta WhatsApp Cloud API com fallback para links `wa.me`.
- **Conta, Perfil e Avaliações:**
  - Autenticação stateless com **JWT**, senhas criptografadas com **BCrypt** e recuperação de senha por e-mail transacional (**Brevo**).
  - Edição de dados cadastrais persistida no banco (`PUT/PATCH /api/v1/clientes/me`), histórico completo e avaliações com notas de 1 a 5 estrelas.

---

## Arquitetura do Sistema

```mermaid
flowchart LR
    App["App Mobile / Web<br/>React Native + Expo"] -->|HTTP REST + JWT| Api["API REST<br/>Spring Boot 4.1 (Java 21)"]
    Api -->|Spring Security + JJWT| Auth["Validação Stateless<br/>HMAC-SHA256 + BCrypt"]
    Api -->|Spring Data JPA| Db[("PostgreSQL<br/>Neon Database")]
    Api -->|Producer| Rmq["RabbitMQ<br/>CloudAMQP"]
    Rmq -->|Consumer prefetch=1| Api
    Api -->|Pix + Estorno| Mp["Mercado Pago API"]
    Mp -->|Webhook| Api
    Api -->|Recomendações| Ia["Google Gemini API"]
    Api -->|Recuperação de senha| Brevo["Brevo E-mail API"]
    Api -->|Lembretes| Wa["Meta WhatsApp Cloud API"]
```

---

## Tecnologias Utilizadas

### Back-end (`back-end/mobile-api`)
- **Linguagem e Framework:** Java 21, Spring Boot `4.1.1`
- **Persistência:** Spring Data JPA, Hibernate (`ddl-auto: validate`), PostgreSQL (Neon)
- **Segurança:** Spring Security, JJWT `0.12.6` (HMAC-SHA256), BCrypt
- **Mensageria:** Spring AMQP / RabbitMQ (CloudAMQP)
- **Integrações:** Mercado Pago (Pix/Webhook), Google Gemini (IA), Brevo (E-mail)
- **Testes:** JUnit 5, Mockito, Spring MockMvc

### Front-end (`front-end`)
- **Framework:** React Native `0.88.1`, React `19.3.0`, Expo `~58.0.21`
- **UI e Recursos:** `@expo/vector-icons`, `expo-clipboard`, suporte a Android, iOS e Web
- **Testes:** Jest `~30.5.2`, `jest-expo`, `@testing-library/react-native`

---

## 📁 Estrutura do Repositório

```text
Agenda-Rosa-Mobile/
├── back-end/
│   └── mobile-api/
│       ├── src/main/java/com/agendarosa/
│       │   ├── config/          # RabbitMQConfig, SchedulingConfig
│       │   ├── consumer/        # AgendamentoConsumer (processamento da fila)
│       │   ├── controller/      # Controllers REST (/api/v1/...)
│       │   ├── dto/             # Records de entrada/saída
│       │   ├── exception/       # GlobalExceptionHandler
│       │   ├── model/           # Entidades JPA mapeadas ao schema Neon
│       │   ├── producer/        # AgendamentoProducer
│       │   ├── repository/      # Repositórios Spring Data JPA
│       │   ├── scheduler/       # LembreteAgendamentoScheduler
│       │   ├── security/        # SecurityConfig, JwtService, JwtAuthenticationFilter
│       │   └── service/         # Regras de negócio e integrações externas
│       ├── src/main/resources/
│       │   ├── application.yaml
│       │   └── application.example.yaml
│       └── src/test/java/       # Suítes unitárias e MockMvc
├── front-end/
│   ├── src/
│   │   ├── components/          # AssistenteRosaFAB, ModalAvaliacao, ModalCheckoutPix
│   │   ├── pages/               # VitrineLojas, Agendamento, MeusAgendamentos, PerfilCliente, Login, Cadastro, EsqueciSenha, BuscaIA
│   │   ├── services/            # Cliente HTTP (api.js) e serviços por domínio
│   │   ├── styles/              # Tema global
│   │   └── utils/               # Validadores e máscaras
│   ├── __tests__/               # Testes unitários e de componentes (Jest)
│   ├── App.js
│   ├── app.json
│   └── eas.json                 # Configuração de build/submit EAS
└── publicacao-lojas/            # Materiais e simuladores para publicação
```

---

## Endpoints da API

Base padrão em produção: `https://agenda-rosa-mobile-workspace.onrender.com/api/v1`

### Autenticação (`/api/v1/auth` — Público)
| Método | Rota | Descrição |
| :--- | :--- | :--- |
| `POST` | `/api/v1/auth/cadastro` | Cadastra novo cliente e retorna token JWT |
| `POST` | `/api/v1/auth/login` | Autentica cliente e retorna token JWT |
| `POST` | `/api/v1/auth/esqueci-senha` | Envia código de 6 dígitos por e-mail (Brevo) |
| `POST` | `/api/v1/auth/redefinir-senha` | Valida código e atualiza senha com BCrypt |

### Estabelecimentos e Disponibilidade (`/api/v1/estabelecimentos` — Público)
| Método | Rota | Descrição |
| :--- | :--- | :--- |
| `GET` | `/api/v1/estabelecimentos` | Lista lojas com filtros (`cidade`, `bairro`, `nome`, `tipoServico`) |
| `GET` | `/api/v1/estabelecimentos/{id}` | Detalhes de um estabelecimento |
| `GET` | `/api/v1/estabelecimentos/{id}/servicos` | Serviços ativos da loja |
| `GET` | `/api/v1/estabelecimentos/{id}/profissionais` | Profissionais ativos da empresa |
| `GET` | `/api/v1/estabelecimentos/{id}/horarios-disponiveis` | Grade real (`data`, `profissionalId`, `servicoId`, `duracaoMinutos`) |
| `GET` | `/api/v1/estabelecimentos/tipos` | Tipos de serviço distintos |
| `GET` | `/api/v1/estabelecimentos/cidades` | Cidades disponíveis |
| `GET` | `/api/v1/estabelecimentos/bairros` | Bairros filtrados por `cidade` |

### Agendamentos (`/api/v1/agendamentos` — Requer JWT)
| Método | Rota | Descrição |
| :--- | :--- | :--- |
| `POST` | `/api/v1/agendamentos` | Valida regras (*fail-fast*) e enfileira reserva no RabbitMQ (`202 Accepted`) |
| `POST` | `/api/v1/agendamentos/validar-lote` | Valida atomicamente sequência de múltiplos serviços |
| `POST` | `/api/v1/agendamentos/sincrono` | Criação síncrona direta (`201 Created`) |
| `GET` | `/api/v1/agendamentos/me` | Lista agendamentos do cliente autenticado |
| `PATCH` / `POST` | `/api/v1/agendamentos/{id}/cancelar` | Cancela agendamento e aciona estorno automático se pago |

### Cliente, Pagamentos, Avaliações, IA e WhatsApp
| Método | Rota | Acesso | Descrição |
| :--- | :--- | :--- | :--- |
| `GET` | `/api/v1/clientes/me` | JWT | Dados do cliente autenticado |
| `PUT` / `PATCH` | `/api/v1/clientes/me` | JWT | Atualiza nome, telefone, cidade e bairro no banco |
| `POST` | `/api/v1/pagamentos/agendamento/{id}/pix` | JWT | Gera cobrança Pix no Mercado Pago |
| `POST` | `/api/v1/pagamentos/webhook` | Público | Recebe notificação de pagamento do Mercado Pago |
| `POST` | `/api/v1/avaliacoes` | JWT | Envia avaliação de atendimento |
| `GET` | `/api/v1/avaliacoes/estabelecimento/{id}` | Público | Lista avaliações de uma loja |
| `GET` | `/api/v1/avaliacoes/me` | JWT | Lista avaliações enviadas pela cliente |
| `POST` | `/api/v1/estabelecimentos/ia/consultar` | Público | Consulta recomendações da Assistente Rosa IA |
| `POST` | `/api/v1/estabelecimentos/ia/confirmar-agendamento` | JWT | Efetiva agendamento assistido pela IA |
| `GET` | `/api/v1/estabelecimentos/whatsapp/lembretes/meus` | JWT | Lista lembretes configurados do cliente |
| `POST` | `/api/v1/estabelecimentos/whatsapp/lembretes/enviar-meus` | JWT | Envia blocos dos agendamentos ativos no WhatsApp |

---

## Variáveis de Ambiente

Veja o modelo completo em [`back-end/mobile-api/src/main/resources/application.example.yaml`](back-end/mobile-api/src/main/resources/application.example.yaml).

| Variável | Obrigatória | Descrição |
| :--- | :--- | :--- |
| `PORT` | Não | Porta HTTP do servidor (padrão `8080`) |
| `DB_URL` | Sim | URL JDBC do PostgreSQL / Neon (`jdbc:postgresql://...`) |
| `DB_USERNAME` | Sim | Usuário do banco PostgreSQL |
| `DB_PASSWORD` | Sim | Senha do banco PostgreSQL |
| `RABBITMQ_URL` | Sim (produção) | String AMQP do RabbitMQ / CloudAMQP (`amqps://...`) |
| `JWT_SECRET` | Recomendado | Chave secreta HMAC-SHA256 (mín. 256 bits) |
| `BREVO_API_KEY` | Opcional | Chave de API da Brevo para envio de e-mail |
| `BREVO_SENDER_EMAIL` | Opcional | E-mail remetente verificado na Brevo |
| `MERCADO_PAGO_ACCESS_TOKEN` | Opcional | Token do Mercado Pago para geração/estorno Pix |
| `MERCADO_PAGO_NOTIFICATION_URL` | Opcional | URL pública do webhook de pagamentos |
| `GEMINI_API_KEY` | Opcional | Chave da API do Google Gemini para a Rosa IA |
| `WHATSAPP_ACCESS_TOKEN` | Opcional | Token da Meta WhatsApp Cloud API |
| `WHATSAPP_PHONE_NUMBER_ID` | Opcional | ID do número na Meta WhatsApp Cloud API |

---

## Como Executar Localmente

### Pré-requisitos
- **Java 21+**
- **Node.js 18+** e **npm**
- Banco PostgreSQL (Neon ou local) com o schema já criado (`ddl-auto: validate`)

### 1. Back-end (Spring Boot)

```powershell
cd back-end/mobile-api

# Configure as variáveis de ambiente necessárias no terminal (ex.: DB_URL, DB_USERNAME, DB_PASSWORD, RABBITMQ_URL)
.\mvnw.cmd spring-boot:run
```

A API ficará disponível em `http://localhost:8080`.

### 2. Front-end (Expo / React Native)

> Por padrão, [`front-end/src/services/api.js`](front-end/src/services/api.js) aponta para a API em produção no Render (`https://agenda-rosa-mobile-workspace.onrender.com/api/v1`). Para apontar para seu back-end local, altere `API_BASE_URL` para `http://localhost:8080/api/v1` (ou o IP da sua máquina na rede ao testar em celular físico).

```powershell
cd front-end
npm install
npm start
```

Atalhos disponíveis no `package.json`:
- `npm run android` — abre no emulador/dispositivo Android
- `npm run ios` — abre no simulador iOS
- `npm run web` — abre a versão Web no navegador

---

## Testes Automatizados

### Back-end (JUnit 5 + Mockito + MockMvc)

```powershell
cd back-end/mobile-api
.\mvnw.cmd test
```

> **Observação:** `MobileApiApplicationTests` sobe o contexto completo do Spring Boot e exige `DB_URL`, `DB_USERNAME` e `DB_PASSWORD` definidos no ambiente. Para rodar apenas os testes unitários e de controllers sem banco conectado, você pode executar com `-Dtest="*ServiceTest,*ControllerTest,*ConsumerTest,*ProducerTest,*ClientTest"`.

### Front-end (Jest + React Native Testing Library)

```powershell
cd front-end
npm test -- --watchAll=false
```

---

##  Deploy e Distribuição

- **Back-end:** implantado no **Render** com deploy contínuo a partir da branch `main`.
- **Banco de Dados:** **Neon PostgreSQL** compartilhado com a plataforma Web.
- **Mensageria:** **CloudAMQP** (RabbitMQ gerenciado).
- **Aplicativo Mobile:** configurado para build com **Expo EAS** em [`front-end/eas.json`](front-end/eas.json) (`com.agendarosa.mobile`).