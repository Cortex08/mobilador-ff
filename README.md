# MOBILADOR FF — v0.1.0-alpha

App Android nativo (Kotlin + Jetpack Compose) para mapear teclado e mouse físicos em toques no Free Fire — **sem root, sem PC, sem emulador, sem exigir internet**. Ver `VIABILIDADE_TECNICA.md` para a investigação técnica completa (mecanismos do Android investigados, arquitetura escolhida e por quê, limitações estruturais e desvios conscientes em relação ao escopo original).

## Estrutura do projeto

```
mobilador-ff/
├── app/            módulo único: domínio, dados (Room/DataStore), serviço de
│                   acessibilidade, overlay/HUD, telas Compose, assistente de 1ª
│                   execução, "Abrir Free Fire" e a tela "Testar mapeamento"
├── VIABILIDADE_TECNICA.md
└── README.md
```

### Dentro de `app/`

- `domain/` — núcleo puro Kotlin (sem dependência do Android): `MappingEngine`, `SessionCoordinator`/`SessionStateMachine`, `SensitivityManager`, `ProfileOperations`/`ProfileValidator`, modelos (`MappingProfile`, `ControlMapping`, etc). Coberto por testes unitários puros.
- `data/` — Room (`DeviceEntity`, `ProfileEntity`, `MappingEntity`, `SensitivityEntity`, `SessionEntity`), DataStore (`AppPreferences`, no lugar da `AppSettingsEntity` do escopo original — ver Seção 6 de `VIABILIDADE_TECNICA.md`), repositórios e módulos Hilt.
- `device/` — `DeviceConnectionMonitor`, classificação de periféricos (`PeripheralClassifier`).
- `accessibility/` — `MobiladorAccessibilityService`: captura teclado via `onKeyEvent`, mouse via `PointerCaptureWindow`, despacha gestos via `GestureDispatcher`, reconcilia o estado da sessão (`SessionCoordinator`) com periféricos conectados e perfil ativo.
- `overlay/` — `HudOverlay` (HUD de status, `TYPE_ACCESSIBILITY_OVERLAY`, sem permissão extra).
- `presentation/` — telas Compose (Splash, Wizard de 1ª execução, Dashboard, Dispositivos, Perfis, Editor de controles, Sensibilidade, Configurações, Diagnóstico, Privacidade/Termos, Testar mapeamento) + navegação.
- `integration/` — `FreeFirePackages`: detecção do pacote instalado do Free Fire (clássico ou MAX) e intents de abertura/Play Store, usados pelo botão "Abrir Free Fire" e pela ativação automática da sessão.
- `diagnostics/` — `DiagnosticsReport`, relatório exportável sem dados pessoais nem identificadores de hardware.
- `permissions/` — `PermissionsHelper`: só consulta e abre telas do Android; **nunca ativa acessibilidade sozinho**.
- `res/values{,-en,-es}/` — i18n completo (pt-BR, en, es), trocável em tempo real via Configurações.

### Testar mapeamento e abertura do Free Fire

O app é um único APK (o antigo app `:demo` separado foi incorporado como a tela "Testar mapeamento", acessível pelo Dashboard e reaproveitada no passo 7 do assistente). Ela mostra uma área com alvos circulares que respondem a toque, para o usuário confirmar que o serviço de acessibilidade está realmente convertendo teclado/mouse em toques, sem precisar arriscar isso direto no Free Fire.

O Dashboard também tem um botão "Abrir Free Fire" (`com.dts.freefireth`/`com.dts.freefiremax`, com fallback para a Play Store caso nenhum esteja instalado). Além disso, o `MobiladorAccessibilityService` detecta sozinho quando o Free Fire passa a ocupar a tela em primeiro plano (via eventos `TYPE_WINDOW_STATE_CHANGED`) e ativa a sessão automaticamente quando as condições de prontidão já estão satisfeitas — sem exigir o toque manual em "Iniciar sessão" — e pausa a sessão automaticamente ao sair do jogo, se foi ela quem a iniciou.

### Botão flutuante em jogo (painel rápido)

Enquanto a sessão está ativa/pausada, uma bolha arrastável (`QuickPanelOverlay`) fica por cima do jogo — só ela é tocável, o resto da tela continua livre para os toques do jogo. Tocar nela abre um painel pequeno com: pausar/retomar/parar a sessão, presets e sliders de sensibilidade (mira horizontal/vertical, aplicados ao perfil ativo em tempo real) e os controles de HUD (mostrar/ocultar, opacidade). A posição da bolha é lembrada (`AppPreferences.quickPanelX/Y`, como fração da tela) entre sessões. Essa mudança também corrigiu um ponto que estava em aberto: as preferências de HUD da tela de Configurações existiam mas não eram de fato aplicadas à `HudOverlay` — agora `MobiladorAccessibilityService` observa essas preferências e aplica em tempo real.

## Build

```bash
./gradlew assembleDebug          # gera o APK debug
./gradlew testDebugUnitTest      # roda os testes unitários do domínio
./gradlew assembleRelease        # gera o APK de release (ver assinatura abaixo)
```

O wrapper (`gradlew`/`gradle/wrapper/`) já está no repositório, apontando para o Gradle 8.9 (compatível com o Android Gradle Plugin 8.6.1 usado aqui). Não é necessário ter o Gradle instalado separadamente.

### Assinatura de release

Nenhuma chave privada fica no repositório (`.gitignore` já exclui `keystore.properties` e arquivos `.jks`/`.keystore`). Para gerar sua própria keystore local:

```bash
keytool -genkeypair -v -keystore release.keystore.jks -alias mobilador_ff \
    -keyalg RSA -keysize 2048 -validity 10000
```

Depois crie `keystore.properties` na raiz do projeto:

```properties
storeFile=/caminho/absoluto/para/release.keystore.jks
storePassword=...
keyAlias=mobilador_ff
keyPassword=...
```

Sem esse arquivo, `assembleRelease` ainda funciona (gera um APK não assinado para teste local); com ele, o APK sai assinado e pronto para subir ao Google Play Console.

## O que já está implementado

- Núcleo de domínio completo e testado (engine de mapeamento, máquina de estados de sessão, sensibilidade, operações/validação de perfil) — **131 testes unitários passaram neste ambiente**, compilados com Kotlin puro (sem o Android SDK).
- Camada de dados completa: Room (5 entidades), DataStore, repositórios, módulos Hilt.
- Serviço de acessibilidade real: captura de teclado/mouse, despacho de gestos quadro a quadro, overlay/HUD, reconciliação de estado de sessão com periféricos e perfil.
- Todas as telas da Seção 5 do escopo, com i18n completo em 3 idiomas.
- Assistente de primeira execução (8 etapas: apresentação, identificação de periféricos, verificação de compatibilidade, permissões, criação do primeiro perfil, configuração dos controles, teste em ambiente de demonstração, diagnóstico final).
- Diagnóstico exportável, sem dados pessoais.
- App único (sem módulo `:demo` separado): botão "Abrir Free Fire", ativação automática da sessão ao detectar o jogo em primeiro plano, tela "Testar mapeamento" reaproveitada no assistente, ícone adaptável, configuração de assinatura de release, wrapper Gradle.

## Limitação importante deste ambiente (seja honesto ao abrir isto)

Este projeto foi escrito e revisado neste ambiente, que **não tem acesso aos repositórios Maven/Google** (`dl.google.com`, `repo.maven.apache.org`, `plugins.gradle.org` estão bloqueados na rede daqui). Por isso:

- O núcleo de domínio (pasta `domain/`, Kotlin puro) foi de fato compilado e testado aqui.
- O restante do projeto (Compose, Room, Hilt, `AccessibilityService`) **nunca foi compilado de verdade neste ambiente** — toda a auditoria foi feita lendo o código e cruzando manualmente as assinaturas reais de cada classe/método contra quem as chama, não com `./gradlew build`. Isso pegou e corrigiu diversos erros de compilação reais ao longo do projeto, mas não há garantia absoluta de que não sobrou nenhum — o primeiro `./gradlew build` num ambiente com rede (ou no Android Studio) é o próximo passo real de validação.
- Nunca foi testado em aparelho físico com teclado/mouse de verdade.
- A Matriz de Compatibilidade da Seção 17 do escopo (obrigatória, não pode ser suposta) está vazia — só pode ser preenchida testando em aparelhos reais.

## Próximos passos reais

1. Rodar `./gradlew build` num ambiente com rede liberada (ou abrir no Android Studio) e corrigir o que aparecer.
2. Testar em 2-3 aparelhos físicos (Samsung, Motorola, Xiaomi, conforme Seção 17): o serviço de acessibilidade permanece ativo com o Free Fire em tela cheia? O `PointerCaptureWindow` recebe mesmo o movimento relativo de um mouse USB/Bluetooth? A latência do `dispatchGesture` encadeado é aceitável para mira fina?
3. Preencher a Matriz de Compatibilidade da Seção 17 com os resultados reais.
4. Testes instrumentados (Espresso/Compose UI Test) complementando os testes unitários já existentes.
