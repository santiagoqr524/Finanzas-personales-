# Finanzas Familiares

Este repositorio incluye tanto la **app nativa de Android** (`app/`) como la **versión web autocontenida** (`public/index.html` y `index.html`) lista para desplegar en **GitHub + Vercel**.

## Desplegar versión web en Vercel desde GitHub

> Nota: Vercel despliega la versión web estática (`public/index.html`), no archivos binarios APK de Android.

1. Sube los últimos cambios a tu repositorio en **GitHub** (puedes usar **Push to GitHub** en AI Studio o `git push`).
2. Entra a [vercel.com](https://vercel.com) e inicia sesión con tu cuenta de GitHub.
3. Haz clic en **Add New → Project** y selecciona tu repositorio.
4. En **Framework Preset**, selecciona **Other**, deja **Build Command** vacío y **Output Directory** en `public` (ya viene preconfigurado en `vercel.json`).
5. Haz clic en **Deploy**. Vercel publicará `public/index.html` y `public/assets/nido-logo.png`.

## App nativa Android

El código fuente nativo en Kotlin y Jetpack Compose con sincronización en Firebase Firestore se encuentra en `app/src/main/java/com/example/`.
