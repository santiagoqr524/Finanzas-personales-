# Finanzas Familiares

Este repositorio incluye la **app nativa de Android** (`app/`) y la **versión web** (`public/index.html` + `api/firebase-config.js`) lista para desplegar en **GitHub + Vercel**.

## Desplegar versión web en Vercel desde GitHub

> Nota: Vercel despliega la versión web (`public/` + `api/`), no archivos binarios APK de Android.

1. Sube los últimos cambios a tu repositorio en **GitHub**.
2. Entra a [vercel.com](https://vercel.com) → tu proyecto → **Settings → Environment Variables** y agrega:
   - `FIREBASE_API_KEY` = la Web API Key de tu proyecto Firebase (`gen-lang-client-0069959521`, visible en Firebase Console → Configuración del proyecto).
3. En **Settings → Build and Deployment**:
   - **Framework Preset**: `Other`
   - **Build Command**: vacío
   - **Output Directory**: `public` (ya preconfigurado en `vercel.json`)
4. En **Firebase Console → Authentication → Settings → Authorized domains**, agrega tu dominio `.vercel.app` para permitir el inicio de sesión con Google.
5. Haz **Redeploy** en Vercel.

## App nativa Android

El código fuente nativo en Kotlin y Jetpack Compose con sincronización en Firebase Firestore se encuentra en `app/src/main/java/com/example/`.
