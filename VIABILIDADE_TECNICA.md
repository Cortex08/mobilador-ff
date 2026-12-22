# VIABILIDADE TÉCNICA — MOBILADOR FF

Documento exigido pela Seção 2 do escopo, antes de qualquer implementação completa. Baseado em documentação oficial do Android (developer.android.com, source.android.com) e em como mobiladores existentes no mercado (Tocos, Octopus, Panda Mouse e similares) resolvem o mesmo problema.

---

## 1. Resposta objetiva às perguntas do escopo

**É possível implementar o mobilador sem root?**
Sim, parcialmente. É possível **capturar** teclado e mouse sem root (API pública), mas **injetar** essa entrada dentro do Free Fire como se fosse toque exige `AccessibilityService` + `dispatchGesture`, que também não exige root — porém é a única via pública para isso, com as limitações descritas abaixo. Não há nenhuma API Android que permita a um app comum escrever eventos de toque diretamente na janela de outro app sem acessibilidade.

**É possível utilizar teclado e mouse no Free Fire?**
Sim, de forma funcional mas não idêntica a PC. O teclado (W, A, S, D, espaço etc.) e os botões do mouse podem ser mapeados para toques em pontos fixos da tela (equivalente ao HUD do jogo). O movimento do mouse pode ser convertido em um "drag" contínuo na área de mira. A precisão e a suavidade não serão as mesmas de um mouse nativo em PC — é uma emulação, não um jogo com suporte nativo a mouse.

**Como as entradas chegarão ao jogo?**
Fisicamente, teclado/mouse conectados por **USB-OTG** ou **Bluetooth** são reconhecidos pelo próprio Android como dispositivos de entrada padrão (driver de kernel HID + `InputReader`/`InputDispatcher` do sistema) — isso já funciona sem nenhum código nosso, é nativo do Android. O app recebe esses eventos como `KeyEvent` (teclado) e `MotionEvent` com `SOURCE_MOUSE` (mouse) **somente se estiver em primeiro plano**. Como o Free Fire não interpreta `KeyEvent`/`MotionEvent` de mouse (só toque de tela), o MOBILADOR FF precisa ficar com um `AccessibilityService` ativo (que recebe eventos do sistema independentemente de quem está em primeiro plano) e traduzir teclado/mouse em gestos de toque despachados sobre o Free Fire via `dispatchGesture`.

**Como será implementado o movimento do mouse?**
O deslocamento relativo do mouse (`MotionEvent.AXIS_RELATIVE_X/Y` a partir do Android 8, ou cálculo de delta entre eventos em versões anteriores) será acumulado e convertido em um `GestureDescription.StrokeDescription` contínuo (um "drag" que segue o cursor virtual) dentro da área de mira configurada pelo usuário. Esse é o mesmo princípio usado pelos mobiladores comerciais hoje no mercado.

**Como serão realizados os gestos?**
Via `AccessibilityService.dispatchGesture()`, que aceita um `Path` com coordenadas e duração. É a única API pública Android para gerar toques sintéticos em qualquer app em primeiro plano, incluindo jogos. Como cada chamada despacha um quadro por vez (sem suporte a gesto "infinito"), o `GestureDispatcher` só envia o próximo quadro quando o anterior termina (`onGestureFrameResult`), encadeando quadros para simular um "drag" contínuo sem sobreposição de `StrokeDescription`s no mesmo ponteiro.

**Como o teclado e o mouse são efetivamente capturados (implementação real, não apenas teórica)?**
- **Teclado**: o próprio `AccessibilityService` sobrescreve `onKeyEvent(event: KeyEvent): Boolean` — um retorno de callback documentado do framework que entrega teclas ao serviço de acessibilidade ativo, mesmo com outro app (o jogo) em primeiro plano, desde que o serviço declare `FLAG_REQUEST_FILTER_KEY_EVENTS` em seu `AccessibilityServiceInfo`. Não é necessário overlay focável para o teclado.
- **Mouse**: um `PointerCaptureWindow` (janela invisível de 1x1, com `requestPointerCapture()`) hospeda a captura de movimento relativo e cliques do mouse. Essa janela usa `TYPE_ACCESSIBILITY_OVERLAY` quando o serviço de acessibilidade está ativo (não exige a permissão `SYSTEM_ALERT_WINDOW`) e cai para `TYPE_APPLICATION_OVERLAY` como alternativa caso o app precise operar a janela fora do contexto do serviço (exige `canDrawOverlays`).
- O HUD visível ao usuário (`HudOverlay`) é hospedado separadamente, também via `TYPE_ACCESSIBILITY_OVERLAY`, sem permissão extra.

**Quais funcionalidades não são possíveis (sem root)?**
- Latência zero / indistinguível de toque real — há overhead de processamento do gesto.
- Multi-toque simultâneo totalmente livre e arbitrário — `dispatchGesture` suporta múltiplos `Stroke`s num mesmo `GestureDescription`, mas com limite prático de pontos de contato simultâneos e de duração por gesto (no Android atual, dezenas de segundos por gesto, exigindo encadeamento para sessões longas).
- Leitura de dados internos do jogo (HP, posição de inimigos etc.) — isso exigiria ler memória/processo do jogo, o que é explicitamente proibido no escopo e também é proibido pelas políticas do Android.
- Garantia de não-detecção: o uso de `AccessibilityService` para gerar toques em outro app é um padrão reconhecido (inclusive documentado por frameworks de detecção de ameaças mobile) e pode, em tese, ser identificado por sistemas anticheat como comportamento não humano caso o jogo monitore isso. Isso não é hipotético: é a mesma razão pela qual mobiladores comerciais evitam prometer "sem risco de banimento" — e por isso o próprio escopo pede para não garantir ausência de banimento.

**Quais aparelhos são compatíveis?**
Qualquer aparelho Android 9+ com suporte a USB Host (OTG) e/ou Bluetooth HID host (a maioria dos aparelhos modernos tem; alguns fabricantes bloqueiam via firmware — precisa ser validado na prática, por isso a Matriz de Compatibilidade da Seção 17 é obrigatória e não pode ser preenchida por suposição).

**Qual é a melhor arquitetura?**
Um serviço de acessibilidade (`AccessibilityService`) rodando em primeiro plano, ouvindo eventos de teclado/mouse físico através do próprio pipeline de input do Android (capturados via uma `View`/overlay invisível que tem foco, ou via leitura de `InputDevice` quando aplicável) e traduzindo-os, através do `MappingEngine`, em `dispatchGesture` sobre a tela — com uma camada de overlay (`TYPE_APPLICATION_OVERLAY`) para a UI de controle rápido. Detalhado na Seção 2 abaixo.

---

## 2. Mecanismos investigados

| Mecanismo | O que permite | Permissões | Versões | Funciona com outro app em 1º plano? | Eventos simultâneos | Tela cheia/jogo | Limitações | Risco |
|---|---|---|---|---|---|---|---|---|
| `InputManager` / `InputDevice` | Enumerar dispositivos de entrada conectados (teclado, mouse), consultar capacidades | Nenhuma permissão especial | Todas suportadas | Só entrega eventos de `KeyEvent`/`MotionEvent` ao app em foco | Sim, mas só quando em foco | Só se o app estiver em foco | Não entrega eventos quando outro app (o jogo) está em primeiro plano | Nenhum |
| USB Host API (`UsbManager`) | Enumerar acessórios USB, obter permissão de acesso a um dispositivo USB | `android.hardware.usb.host` (feature), permissão de runtime por dispositivo | Todas suportadas | Sim, independe de foco (é enumeração, não input) | N/A | N/A | Não é necessária para o teclado/mouse funcionar como input (isso é tratado pelo driver HID do kernel); serve só para identificar fabricante/modelo na tela de diagnóstico. Acesso a baixo nível ao protocolo HID puro (bypass do sistema) exige desvincular o driver de kernel, o que normalmente exige root | Nenhum, se usado só para identificação |
| Bluetooth (perfil HID *host*, não *device*) | Parear e usar teclado/mouse Bluetooth como entrada padrão do sistema | `BLUETOOTH_CONNECT` (Android 12+), pareamento padrão do SO | Nativo desde sempre; `BluetoothHidDevice` (papel inverso, API 28+) não é o usado aqui | Entrega input ao app em foco, igual a USB | Sim | Sim, quando em foco | Alguns fabricantes desabilitam o perfil por firmware; não controlado pelo app | Nenhum |
| `AccessibilityService` | Observar eventos de acessibilidade, consultar árvore de UI, despachar gestos (`dispatchGesture`) e ações globais, mesmo com outro app em primeiro plano | Permissão de Serviço de Acessibilidade (ativada manualmente pelo usuário em Configurações) | Todas suportadas; `dispatchGesture` desde API 24 | **Sim — é a única forma pública de agir sobre outro app em 1º plano** | Múltiplos `StrokeDescription` num mesmo `GestureDescription`, limitado pela plataforma | Sim, funciona sobre jogos em tela cheia | Gestos têm duração/patch limitados por chamada, exigindo encadeamento para movimento contínuo; app precisa permanecer qualificado como serviço de acessibilidade legítimo nas políticas da Play Store | Uso de acessibilidade para automatizar toque em outro app é um padrão monitorado por frameworks de detecção de ameaças; pode ser sinalizado por anticheats que verifiquem serviços de acessibilidade ativos |
| `AccessibilityService.dispatchGesture` | Já coberto acima | — | API 24+ | — | — | — | — | — |
| `WindowManager` + `TYPE_APPLICATION_OVERLAY` | Desenhar UI flutuante sobre outros apps (HUD de controle rápido, editor) | `SYSTEM_ALERT_WINDOW` (concedida via tela de configurações, Android 6+) | Todas suportadas | Sim | N/A | Sim | Overlay pode capturar toque se for focável, o que bloquearia o jogo — precisa ser configurado como não-focável quando não estiver em edição | Baixo, é uso documentado e comum (apps de HUD, mensageiros) |
| `KeyEvent` / `MotionEvent` | Representação padrão de tecla/mouse no Android | — | Todas | Só quando app está em foco | Sim | Sim, se em foco | Já coberto acima | Nenhum |
| APIs privadas / exploração de vulnerabilidade | Fora de escopo — não serão usadas | — | — | — | — | — | — | Proibido pelo próprio escopo e por este documento |

---

## 3. Arquitetura recomendada

```
Teclado/Mouse (USB-OTG ou Bluetooth)
        │  (driver HID do kernel — nativo do Android, sem código nosso)
        ▼
Sistema Android (InputReader/InputDispatcher)
        │
        ├─ Teclado → AccessibilityService.onKeyEvent() (FLAG_REQUEST_FILTER_KEY_EVENTS)
        │
        └─ Mouse → PointerCaptureWindow (TYPE_ACCESSIBILITY_OVERLAY, requestPointerCapture())
        │
        ▼
MappingEngine (traduz tecla/botão/movimento → ação configurada no perfil)
        │
        ▼
AccessibilityService do MOBILADOR FF
        │  GestureDispatcher: dispatchGesture() quadro a quadro, encadeado
        ▼
Free Fire (recebe como se fosse toque na tela)
```

Essa é, em essência, a mesma arquitetura usada pelos mobiladores comerciais hoje disponíveis — a diferença entre produtos está na qualidade da calibração de mira (como o `MappingEngine` converte delta de mouse em velocidade de "drag"), na UI/UX do editor de controles e na robustez da reconexão/diagnóstico, não em alguma API secreta.

### Por que não usar só `KeyEvent`/`MotionEvent` de uma `Activity` comum?
Porque eles só chegam ao app que está em foco. Se o Free Fire está em primeiro plano, é ele (e não o MOBILADOR FF) quem receberia `KeyEvent`/`MotionEvent` de uma Activity comum — e o Free Fire os ignora, pois não foi feito para teclado/mouse. A solução é dividir a captura entre dois canais privilegiados do próprio `AccessibilityService`, que continuam recebendo entrada mesmo com o jogo em foco: `onKeyEvent()` para teclado (callback nativo do serviço) e um `PointerCaptureWindow` overlay para mouse (captura de ponteiro relativo). Nenhum dos dois depende do Free Fire estar em segundo plano.

## 4. O que NÃO é tecnicamente possível sem privilégios especiais (root)

- Acesso a relatórios HID brutos sem passar pelo pipeline padrão do Android (latência menor, mas exige desvincular driver de kernel).
- Injeção de toque "indistinguível" de verdadeiro no nível do driver (dispatchGesture é reconhecível como gesto sintético por quem monitorar certas APIs do sistema).
- Qualquer leitura de estado interno do jogo (não é necessária para esta arquitetura e é proibida pelo escopo).

## 5. Conclusão

O mapeamento completo (teclado + mouse → toque) **é tecnicamente viável sem root**, usando exclusivamente APIs públicas (`InputManager`, USB Host API, Bluetooth, `AccessibilityService`, `WindowManager`), mas com três limitações estruturais que devem ser comunicadas ao usuário final e não escondidas:

1. **Precisão de mira**: emulação de toque via gesto não é idêntica a um mouse nativo; depende de calibração fina de sensibilidade.
2. **Continuidade de movimento**: gestos têm limite de duração por chamada; movimento contínuo de mira exige encadeamento de gestos, o que pode introduzir microinterrupções perceptíveis em partidas muito longas de mira fina.
3. **Risco de detecção**: manter um serviço de acessibilidade ativo gerando toques sintéticos durante uma partida é um padrão que sistemas anticheat podem, em princípio, monitorar. O produto não deve declarar nem implicar "indetectável" ou "sem risco de banimento" — conforme o próprio escopo já exige.

Não é possível, e este documento não tentará fingir, que o mobilador oferecerá experiência idêntica a mouse/teclado nativos de PC. É possível, sim, oferecer uma experiência funcional, configurável e estável — que é exatamente o que a Seção 23 (critérios de aceitação) pede.

## 6. Desvios conscientes em relação ao escopo original, e por quê

- **`AppSettingsEntity` (Room) substituída por `AppPreferences` (DataStore)**: o escopo (Seção 13) lista `AppSettingsEntity` como entidade Room. Na implementação, as preferências do app (tema, idioma, auto-conexão, overlay, diagnóstico) foram colocadas no Jetpack DataStore em vez de uma tabela Room. Motivo: são pares chave-valor simples, sem relações, consultados reativamente (`Flow`) a cada tela — exatamente o caso de uso para o qual o DataStore foi desenhado pelo próprio Android, evitando o overhead de uma tabela de uma linha só no Room. As demais 5 entidades (`DeviceEntity`, `ProfileEntity`, `MappingEntity`, `SensitivityEntity`, `SessionEntity`) seguem em Room, como pedido.
- **"Teste em ambiente de demonstração" (etapa 7 do assistente e tela "Testar mapeamento" do Dashboard) não simula o Free Fire**: é uma área de alvos simples, embutida no próprio app (antes um app `:demo` separado, incorporado ao app único), não uma cópia do jogo. Isso é deliberado: fingir uma réplica do Free Fire seria uma funcionalidade "inventada" que o próprio escopo proíbe (Seção 9 — nunca fingir recursos). O objetivo real da etapa é deixar o usuário confirmar que o `AccessibilityService` está traduzindo teclado/mouse em toques de verdade, em qualquer app — o que a área de alvos demonstra com honestidade.
- **Ativação automática ao detectar o Free Fire não é mágica nem contorna o consentimento do usuário**: o `AccessibilityService` já recebe eventos `TYPE_WINDOW_STATE_CHANGED` de qualquer app em primeiro plano (não precisa de `canRetrieveWindowContent`, nem de permissão extra); o app só compara `event.packageName` contra os dois nomes de pacote conhecidos do Free Fire. A sessão só é iniciada automaticamente quando as mesmas condições de prontidão do botão manual já estão satisfeitas (dispositivo conectado, perfil carregado, serviço ativo) — e o serviço de acessibilidade em si continua exigindo ativação manual e explícita do usuário nas Configurações do Android, como sempre.
- **"Verificar atualizações" nas Configurações não faz chamada de rede**: como o app não tem (e não deveria ter, por exigência do escopo) requisito de internet, essa tela explica isso ao usuário e aponta que novas versões chegam como APK assinado pelo desenvolvedor, em vez de simular uma verificação que não existe.
