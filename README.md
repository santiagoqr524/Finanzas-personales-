# Finanzas Familiares

Este repositorio incluye tanto la **app nativa de Android** (`app/`) como la **versión web autocontenida** (`index.html`) lista para desplegar en **GitHub + Vercel**.

## Desplegar versión web en Vercel desde GitHub

> Nota: Vercel despliega aplicaciones web estáticas (`index.html`), no archivos binarios APK de Android.

1. Sube este proyecto a un repositorio en tu cuenta de **GitHub** (puedes usar la opción **Push to GitHub** en el menú de AI Studio o `git push`).
2. Entra a [vercel.com](https://vercel.com) e inicia sesión con tu cuenta de GitHub.
3. Haz clic en **Add New → Project** y selecciona tu repositorio.
4. En **Framework Preset**, selecciona **Other** (sitio estático), deja **Build Command** vacío y **Output Directory** vacío (o `.`).
5. Haz clic en **Deploy**. Vercel publicará `index.html` usando `vercel.json`.

## App nativa Android

El código fuente nativo en Kotlin y Jetpack Compose con sincronización en Firebase Firestore se encuentra en `app/src/main/java/com/example/`.
