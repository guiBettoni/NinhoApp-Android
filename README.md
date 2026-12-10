# Ninho Android

Aplicativo nativo para acompanhar os cuidados do bebê. O projeto usa Java, layouts XML e Gradle em Groovy.

## O que o app faz

- Registra mamadas, sono, extração de leite, fraldas e medicamentos.
- Mantém histórico local, editável e exportável em backup JSON.
- Permite compartilhar registros entre aparelhos pelo código da família.
- Tem lembretes, resumo para o pediatra, tema claro e escuro.
- Mostra o horário da última mamada e há quanto tempo ela aconteceu.
- Atualiza os dados ao puxar a tela para baixo ou tocar no indicador da família.

O app começa sem registros ou medicamentos de exemplo. O perfil e os dados podem ser alterados no próprio aplicativo.

## Abrir e gerar o APK

Abra esta pasta no Android Studio. É necessário o Android SDK 36 e JDK 21. No Windows, também é possível gerar o APK de depuração pelo terminal:

```bat
gradlew.bat assembleDebug
```

O arquivo será criado em `app/build/outputs/apk/debug/app-debug.apk`.

## Dados e sincronização

Os registros ficam em um banco local Room. Cada aparelho mantém sua própria cópia; quando há conexão, as alterações são combinadas pelo código da família. A versão web e a versão Android podem compartilhar registros se usarem o mesmo código. O armazenamento local de cada uma continua separado.

A opção de excluir registros marca como excluídos os registros que aquele aparelho conhece e envia essas exclusões aos outros aparelhos. O app não substitui um conjunto inteiro de dados por um retrato vazio recebido durante a atualização.

## Arquivos do projeto

- `app/src/main/java/`: código Java.
- `app/src/main/res/`: layouts, textos, cores e imagens utilizados pelo app.
- `gradle/`, `build.gradle` e `settings.gradle`: configuração de compilação.
- `docs/`: documentos do projeto; não são carregados pelo aplicativo.

Para as instruções de configuração e uso das telas, consulte [`MANUAL_DE_USO.md`](MANUAL_DE_USO.md).
