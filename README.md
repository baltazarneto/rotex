# RoteiroLab

Aplicativo Android (Kotlin + Jetpack Compose + Material 3) para criadores de YouTube analisarem vídeos de referência, gerarem narrações virais em qualquer idioma com recomendação automática de formato (**Curta / Shorts** ou **Longa / Completa**) e editarem vídeos com cortes sincronizados ao áudio da narração.

## Principais Funcionalidades

- **Estudo de Vídeos de Referência (DNA Viral):** faça upload de vídeos da galeria para extrair fórmula de gancho, ritmo de cortes, estrutura narrativa, tom de voz, CTA e regras de retenção.
- **Análise de Vídeo & Recomendação de Duração:** analisa os quadros e o tempo real do vídeo da galeria para indicar automaticamente se a história rende melhor em formato **Curto** ou **Longo**, com estimativa de tempo de fala.
- **Narração Viral Multilíngue:** gera ganchos de impacto, roteiro completo, títulos alternativos, descrição SEO, conceito de thumbnail e tags em qualquer idioma (com modo teleprompter integrado).
- **Editor de Vídeo com Cortes (Media3 Transformer):** ajuste cortes por tempo e fala, faça upload do áudio da narração da galeria (`audio/*`), escolha manter ou mutar o áudio original, ajuste automaticamente os cortes à duração do áudio e exporte em MP4.
- **Acesso Direto (sem login obrigatório):** entra direto no Estúdio e salva estilos e projetos localmente no aparelho, com sincronização opcional na nuvem via conta Google (Firebase Firestore + Credential Manager).

## Permissões e Privacidade

- Usa **Android Photo Picker** (`PickVisualMedia`) e **Storage Access Framework** (`OpenDocument`) sem solicitar permissões amplas de leitura da galeria.
- Exportação salva em `Movies/RoteiroLab` via `MediaStore` (Android 10+) e compartilhamento via `FileProvider`.

## Configuração e Build

1. Abra o projeto no Android Studio (AGP 9.1+, JDK 11+).
2. Garanta que `app/google-services.json` e `app/src/main/res/values/firebase_applet_config.xml` correspondam ao seu projeto Firebase com **Firebase Auth (Google Sign-In)**, **Cloud Firestore** e **Firebase AI Logic** ativados.
3. Compile com:
   ```bash
   ./gradlew :app:assembleDebug
   ```
4. Execute os testes das regras do Firestore:
   ```bash
   FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js
   ```

## Baixar o APK pelo GitHub Actions

O projeto já inclui o workflow `.github/workflows/build-apk.yml`.

1. Envie o código para o GitHub.
2. Abra a aba **Actions** no repositório (o build inicia automaticamente no `push` para `main`/`master` ou pode ser disparado em **Run workflow**).
3. Ao concluir, abra a execução e baixe o arquivo **`RoteiroLab-APK`** na seção **Artifacts**.
4. *(Opcional)* Se o arquivo `app/google-services.json` não estiver no repositório do GitHub, cadastre o secret `GOOGLE_SERVICES_JSON` (conteúdo JSON ou base64) nas configurações do repositório para que o login Google, Firestore e IA funcionem no APK gerado.
5. *(Opcional)* Para manter o mesmo SHA-1 do login Google em builds no GitHub, cadastre o secret `DEBUG_KEYSTORE_BASE64` nas configurações do repositório.

