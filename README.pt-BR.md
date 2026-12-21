# Smbox

[English](README.md) | **Português (Brasil)**

O Smbox é um aplicativo de desktop pequeno e simples para anotar pensamentos que não foram feitos para
se tornarem públicos. Pense em brainstorms de escrita livre, como os que às vezes são sugeridos em
terapia ou em outros tratamentos: ele funciona mais como um diário pessoal do que como uma ferramenta
de notas ou de publicação. Não há compartilhamento, conta nem nuvem; o que você escreve fica no seu
computador.

Você escreve posts com data e texto formatado, organiza-os em categorias e faz buscas, numa janela de
três painéis: categorias à esquerda, a lista de posts no meio e o post aberto à direita. Ele roda no
Linux e no Windows, em inglês ou português do Brasil, e funciona totalmente offline: seus posts ficam
num arquivo SQLite na sua pasta pessoal.

![Smbox com a lista de posts e um post aberto](docs/images/smbox.png)

## Recursos

- Posts com data, título e texto formatado: títulos, negrito, itálico, listas, listas de tarefas,
  citações, código, tabelas e links. O conteúdo é guardado em Markdown.
- Categorias, mostradas como pastas. Um post pode estar em várias categorias.
- Busca por título, conteúdo ou data (`AAAA-MM-DD`).
- Links nos posts abrem no seu navegador de costume.
- Inglês e português do Brasil, trocados na própria janela.
- Não precisa de conta, servidor nem conexão com a internet para usar.

## Requisitos

| Para | Você precisa de |
|---|---|
| Compilar | **JDK 25** (por exemplo, Eclipse Temurin 25), com `java` e `jpackage` no `PATH`. O Gradle vem com o projeto (`./gradlew`). |
| Primeira compilação | Acesso à internet. O Gradle baixa as bibliotecas Java, o Node.js e os pacotes npm do editor, e a ferramenta de linha de comando do Tailwind CSS. As compilações seguintes e o próprio aplicativo funcionam offline. |
| Instalador para Linux | Um sistema baseado em Debian (Debian, Ubuntu, Mint...) com `dpkg-deb` e `fakeroot`. |
| Instalador para Windows | Windows, com o [WiX Toolset](https://wixtoolset.org/) no `PATH`, que o `jpackage` usa para gerar arquivos `.msi`. |

Os instaladores trazem o próprio Java, então o computador onde você instala o Smbox não precisa ter
Java.

## Compilar e instalar no Linux (.deb)

```bash
git clone https://github.com/psoa/smbox.git
cd smbox
./gradlew jpackageLinux
```

O instalador é gerado em `build/jpackage/smbox_<versão>_amd64.deb`. Instale com:

```bash
sudo apt install ./build/jpackage/smbox_0.1.0_amd64.deb
```

O Smbox aparece então no menu de aplicativos (grupo "Office"). Ele é instalado em `/opt/smbox`.

Para atualizar, compile e instale o `.deb` mais novo da mesma forma. Para desinstalar, rode
`sudo apt remove smbox`. Nenhuma das duas coisas mexe nas suas anotações.

## Compilar e instalar no Windows (.msi)

O `jpackage` não consegue gerar um instalador para Windows no Linux, então rode isto no Windows:

```bat
git clone https://github.com/psoa/smbox.git
cd smbox
gradlew.bat jpackageWindows
```

Execute o `.msi` que fica em `build\jpackage\`. Ele adiciona o Smbox ao menu Iniciar e à área de
trabalho, e permite escolher a pasta de instalação.

> O instalador para Windows ainda não foi testado na versão atual.

## Rodar sem instalar

Com o JDK 25, você também pode gerar o aplicativo como um único jar e rodá-lo diretamente:

```bash
./gradlew bootJar
java -jar build/libs/smbox-0.1.0-SNAPSHOT.jar
```

O jar contém o JavaFX do sistema operacional em que foi gerado, então gere-o no mesmo tipo de sistema
em que vai rodá-lo. `./gradlew exportJar` copia o jar para `~/app/smbox/smbox.jar` (escolha outra
pasta com `-PexportDir=<caminho>`).

## Seus dados

Na primeira execução, o Smbox cria uma pasta `smbox` na sua pasta pessoal (`%USERPROFILE%\smbox` no
Windows):

| Caminho | Para quê |
|---|---|
| `smbox/data/smbox.db` | Suas anotações (banco de dados SQLite) |
| `smbox/settings.properties` | Idioma escolhido |
| `smbox/window.properties` | Tamanho e posição da janela |
| `smbox/smbox.log` | Log do aplicativo |
| `smbox/smbox.lock` | Garante que só um Smbox rode por vez |

Para fazer uma cópia de segurança das suas anotações, feche o Smbox e copie `smbox/data/smbox.db`.
Instalar, atualizar ou remover o Smbox nunca altera essa pasta.

Se o Smbox já estiver aberto, abri-lo de novo mostra "Smbox is already running" em vez de uma segunda
janela.

## Desenvolvimento

```bash
./gradlew bootRun          # abre o aplicativo com recarga automática
./gradlew test             # testes Java
scripts/verify.sh          # tudo o que o CI roda: arquivos de mensagens, testes Java e do editor
```

Atenção: o `bootRun` usa a sua pasta `~/smbox` de verdade, então abre as suas próprias anotações.

O Smbox é um aplicativo Spring Boot 3.5 com páginas Thymeleaf e SQLite, exibido numa WebView do
JavaFX. O editor é feito com TipTap. O [AGENTS.md](AGENTS.md) descreve o código e as regras para
alterá-lo, o [docs/process/README.md](docs/process/README.md) descreve como as mudanças são planejadas
e revisadas, e a pasta [docs/requirements/](docs/requirements/README.md) descreve o que o aplicativo
faz hoje. Esses documentos estão em inglês.

## Licença

Copyright (C) 2020-2026 psoa

O Smbox é software livre: você pode usá-lo, estudá-lo, alterá-lo e compartilhá-lo, inclusive em
versões alteradas, nos termos da [Licença Pública Geral GNU, versão 3](LICENSE) (GPL-3.0) ou, se
preferir, de qualquer versão posterior. Se você distribuir o Smbox ou uma versão alterada, deve fazê-lo
sob a mesma licença e disponibilizar o código-fonte.

**O Smbox é fornecido "como está", sem nenhuma garantia.** O autor não se responsabiliza pela forma
como ele é usado, nem por qualquer perda ou dano resultante do seu uso, inclusive a perda de anotações.
Use por sua conta e risco e mantenha cópias de segurança. Veja as seções 15 e 16 da
[licença](LICENSE). O texto em inglês da licença é o único com valor legal; esta seção é apenas um
resumo.

## Software de terceiros

O Smbox inclui bibliotecas, fontes (Inter e Merriweather) e ícones (Font Awesome Free) de terceiros.
Eles estão listados, com suas licenças, em
[THIRD-PARTY-NOTICES.txt](src/main/resources/THIRD-PARTY-NOTICES.txt), e mantêm as próprias licenças.
