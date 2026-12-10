# Manual de uso — Ninho Android

Este é o aplicativo Android nativo. O projeto é escrito em Java e usa telas XML; não há código Kotlin.

## Primeiro acesso

1. Escolha **Mãe** ou **Pai**.
2. Informe o nome do bebê e, se quiser, a data de nascimento.
3. Crie um Código da Família e guarde-o. Em cada outro aparelho, use exatamente o mesmo código.
4. Toque em **Começar**.

O app começa sem histórico e sem medicamentos de exemplo. Adicione somente os medicamentos que a família usa. Perfil, medicamentos e registros podem ser editados ou excluídos no aplicativo.

Use um código exclusivo e difícil de adivinhar. Ele identifica a família e também participa da criptografia das mensagens; não o publique nem reutilize senhas de outros serviços.

## No dia a dia

- **Hoje:** registre mamadas, sono, extração de leite e trocas de fralda. A tela mostra o horário da última mamada, há quanto tempo aconteceu e a previsão do próximo intervalo.
- **Remédios:** cadastre, altere ou exclua medicamentos e registre as doses.
- **Histórico:** filtre por tipo e data. Toque em um registro para editá-lo; a exclusão pede confirmação.
- **Pediatra:** consulte o resumo por dia, copie o texto para a consulta e exporte ou importe uma cópia JSON.

Puxe a tela principal para baixo para buscar atualizações da família. Também é possível tocar no indicador da família no topo. O app informa quando conseguiu atualizar ou quando está sem conexão.

## Usar junto com o Ninho Web

Informe o mesmo Código da Família no app Android e na versão web. Com internet, cada aparelho envia suas alterações e recebe as dos demais. O Android guarda os dados em um banco Room no aparelho; a web guarda os seus no armazenamento do navegador. Os bancos não são compartilhados diretamente.

As duas versões usam um relay HTTPS para trocar mensagens compatíveis e criptografadas. A versão web também tem uma conexão Gun adicional entre navegadores, sem a mesma criptografia AES do relay. O Java não usa essa conexão Gun. Mantenha o código da família privado; esse caminho web é um ponto que ainda pode ser simplificado para exigir criptografia em todas as rotas.

O relay serve para transportar alterações; não é o banco permanente da família nem substitui os backups. Cada aparelho mantém seu próprio histórico local.

## Cópias e exclusões

Na tela **Pediatra**, use exportar backup para guardar uma cópia fora do celular. Para restaurar, selecione o arquivo JSON correspondente à família certa.

**Excluir registros conhecidos** marca como excluídos os registros que este aparelho já recebeu e envia as exclusões aos outros aparelhos. Essa ação pode remover esses registros de toda a família. Faça um backup antes de confirmar. Uma atualização normal combina os registros e não substitui o histórico por uma lista vazia.

## Abrir o projeto e gerar um APK

Abra a pasta `NinhoApp-Android` no Android Studio. O projeto usa Android SDK 36 e JDK 21. No Windows, para gerar o APK de depuração, abra um terminal nessa pasta e rode:

```bat
gradlew.bat assembleDebug
```

O APK aparece em `app/build/outputs/apk/debug/app-debug.apk`. A compilação Android não é publicação web nem deploy no Netlify. Para distribuir amplamente, o caminho normal é gerar uma versão de release e publicar na Play Store; para teste, pode instalar o APK de depuração.

## Como ler a documentação e as pastas

- `README.md`: resumo técnico, tecnologias e sincronização.
- `app/src/main/java/com/example/model/`: modelos e formatos de dados.
- `app/src/main/java/com/example/domain/`: regras de mamadas, medicamentos, relatórios e validação.
- `app/src/main/java/com/example/data/`: banco Room, preferências e comunicação de sincronização.
- `app/src/main/java/com/example/ui/`: telas, componentes visuais e estado da interface.
- `app/src/main/res/`: layouts, textos, cores, fontes e imagens carregados pelo app.
- `app/build.gradle`, `build.gradle`, `settings.gradle` e `gradle/`: configuração de compilação.
- `docs/`: os dois PDFs do projeto acadêmico. Eles são documentos de referência e não são instalados no aplicativo.
- `.gitignore`: evita enviar ao Git os builds, caches e o `local.properties` específico de cada computador.

O código Android fica no repositório `guiBettoni/NinhoApp-Android`. Ele é independente do repositório web `guiBettoni/NinhoApp`.
