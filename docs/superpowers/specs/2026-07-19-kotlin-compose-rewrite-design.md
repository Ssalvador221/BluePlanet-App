# BluePlanet App — Reescrita Kotlin + Compose (Clean Architecture)

## Contexto

BluePlanet-App é um app Android de portfólio (projeto de curso SESI/SENAI) escrito em Java,
com Activities monolíticas, mistura inconsistente de Firestore e Realtime Database, sem
arquitetura, sem testes reais, e com `google-services.json` versionado no repositório.

O objetivo desta reescrita é modernizar o projeto completamente: Kotlin + Jetpack Compose +
Clean Architecture, mantendo o mesmo conjunto de features (sem adicionar like/comment, cujos
ícones existem nos layouts atuais mas nunca foram implementados).

## Objetivo

Reescrita completa (não incremental) do app em Kotlin, com arquitetura em camadas, UI 100% em
Jetpack Compose, e Firebase unificado em Firestore (removendo o uso paralelo do Realtime
Database). Visual modernizado com Material 3, mantendo a identidade "planeta azul" do app.

## Decisões de escopo

- **Migração**: reescrita completa, não incremental — projeto é pequeno (~1000 linhas, 9 telas),
  interop Java/Kotlin não compensa.
- **UI**: Jetpack Compose + Material 3 (não Views/XML).
- **Backend**: continua no Firebase (Auth + Firestore + Storage), mas remodelado do zero.
  Realtime Database é removido — hoje ele é usado só em `AddPostActivity`/`SinglePost` de forma
  redundante com o Firestore usado em `RegistroScreen`/`ProfileScrenPage1`.
- **Features**: mesmas de hoje — splash, login, registro, feed, ver post (com delete pelo
  dono), criar post, perfil (editar nome/foto, logout). Sem like/comment.
- **Visual**: modernizado (Material 3), mantendo o tema "planeta azul" e paleta de cores atual
  como referência, não uma cópia pixel-a-pixel das telas atuais.
- **Package/applicationId**: `com.blueplanet.app` (substitui `com.example.saaplication`).
- **Repositório**: mesmo repositório GitHub, nova branch (`refactor/kotlin-compose-rewrite`).
- **Firebase**: projeto atual (`saandroid-ea059`) pode estar inacessível (criado com outro
  email) — pode ser necessário criar um projeto Firebase novo. `google-services.json` passa a
  ficar fora do controle de versão (`.gitignore`).
- **Commits**: Conventional Commits (`feat:`, `fix:`, `chore:`, `refactor:`, `docs:`), tudo
  commitado incrementalmente à medida que cada parte fica pronta.

## Arquitetura

Clean Architecture em 3 camadas, organizada por feature (não por camada no topo):

- **domain** — modelos puros (`User`, `Post`), interfaces de repositório (`AuthRepository`,
  `PostRepository`, `UserRepository`), use cases (`LoginUseCase`, `RegisterUseCase`,
  `LogoutUseCase`, `ObserveAuthStateUseCase`, `ObserveFeedUseCase`, `GetPostUseCase`,
  `CreatePostUseCase`, `DeletePostUseCase`, `ObserveUserProfileUseCase`,
  `UpdateUserProfileUseCase`, `UploadImageUseCase`). Sem dependência de Android/Firebase.
- **data** — implementações dos repositórios usando Firebase SDK (Auth, Firestore, Storage) via
  KTX/coroutines, DTOs e mappers entre documentos Firestore e modelos de domínio.
- **presentation** — um `ViewModel` por tela expondo `StateFlow<UiState>` (sealed class:
  `Loading` / `Success(data)` / `Error(message)`), e a tela em Compose correspondente.

Injeção de dependência via **Hilt**.

Tratamento de erro: `Result<T>` selado (`Success`/`Failure(Throwable)`) retornado pelos use
cases; o ViewModel mapeia falhas do Firebase para mensagens amigáveis em PT-BR (reaproveitando
as mensagens que já existem hoje, ex.: "Email já utilizado, utilize outro email!").

## Stack técnico

Kotlin, Jetpack Compose + Material 3, Navigation Compose, Hilt, Kotlin Coroutines/Flow,
Firebase KTX (Auth, Firestore, Storage — **sem** Realtime Database), Coil para carregamento de
imagens (substitui Glide/Picasso).

## Estrutura de pacotes

```
com.blueplanet.app/
├─ core/           (theme Material 3, componentes de UI reutilizáveis, Result<T>, utils)
├─ di/             (módulos Hilt: FirebaseModule, RepositoryModule)
├─ navigation/     (NavHost, definição de rotas)
├─ splash/
│  └─ presentation/            (SplashScreen + SplashViewModel)
├─ auth/
│  ├─ domain/  data/  presentation/   (Login, Registro)
├─ feed/
│  ├─ domain/  data/  presentation/   (Home/feed, Post detail)
├─ post/
│  ├─ domain/  data/  presentation/   (Criar post)
└─ profile/
   ├─ domain/  data/  presentation/   (Perfil)
```

## Modelo de dados (Firestore)

- `users/{uid}`: `name: String`, `photoUrl: String?`, `createdAt: Timestamp`
- `posts/{postId}`: `title: String`, `description: String`, `imageUrl: String`,
  `authorUid: String`, `authorName: String`, `createdAt: Timestamp`

Regras de segurança (`firestore.rules`, comitadas no repo):
- `users/{uid}`: leitura autenticada; escrita só pelo próprio usuário (`request.auth.uid == uid`).
- `posts/{postId}`: leitura autenticada; criação exige `authorUid == request.auth.uid`;
  update/delete só pelo autor.

## Telas e fluxo de navegação

`Splash` → (auth state via `ObserveAuthStateUseCase`) → não logado: `Login` ⇄ `Registro` |
logado: `Home` (feed) → `PostDetail` (ver post, botão deletar visível se `authorUid` for o
usuário atual) / `AddPost` (via FAB) / `Profile` (editar nome/foto, logout → volta pro `Login`).

## Splash screen: animação do planeta

A tela de splash atual é só uma imagem estática (`splashart.png`) com um delay fixo de 5s antes
de navegar — sem checagem real de estado de autenticação. Na reescrita:

- **Navegação real**: em vez do delay artificial, o `SplashViewModel` chama
  `ObserveAuthStateUseCase` para decidir o destino (Home ou Login). Um delay mínimo de ~1.2s é
  mantido só para a animação não "piscar" em conexões rápidas.
- **Animação (Compose, sem assets externos além de um vetor do planeta)**:
  - Fundo com gradiente radial escuro (tom espaço/noturno, usando as cores atuais do app como
    base).
  - Campo de estrelas: `Canvas` desenhando ~40-60 pontos em posições fixas (seed determinística,
    não `Random()` a cada recomposição), cada uma com brilho pulsando em fase própria via
    `rememberInfiniteTransition` (efeito "cintilando").
  - Planeta central: círculo com gradiente (tons de azul/verde, remetendo ao "planeta azul"),
    com leve textura/sombreamento, em rotação contínua e suave (`rotationZ`, 360° a cada ~14s,
    `LinearEasing`, `RepeatMode.Restart`) — mantém o espírito do `rotato_anim.xml` original, só
    que de verdade renderizado (o XML antigo existe como recurso mas não estava sendo usado em
    lugar nenhum).
  - Um pequeno "satélite"/anel orbitando o planeta em velocidade diferente (elipse ao redor do
    centro), dando profundidade — o toque "mais criativo" pedido.
  - Logo/nome do app (`BluePlanet`) com fade-in + leve scale-up, aparecendo por cima com atraso
    (~300ms) em relação à entrada do planeta.
- Toda a animação roda com `rememberInfiniteTransition`/`animateFloat`, sem necessidade de
  `MediaPlayer`/Lottie/assets animados externos — mantém a stack simples.

## Testes

- Unit tests para use cases (com repositórios fake) e ViewModels (verificando transições de
  `UiState`).
- Pelo menos 1 teste de UI Compose (`ComposeTestRule`) como exemplo de padrão, cobrindo o fluxo
  de login com campos vazios (validação existente hoje).

## Fora de escopo

- Like/comentário nos posts (ícones existem no design atual, mas nunca foram implementados —
  ficam de fora por decisão explícita).
- Troca de provedor de backend (permanece Firebase).
- Migração de dados do projeto Firebase antigo (se ele for recriado do zero).
