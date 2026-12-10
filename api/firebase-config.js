module.exports = (req, res) => {
  res.setHeader("Cache-Control", "no-store");
  res.status(200).json({
    apiKey: process.env.FIREBASE_API_KEY || "",
    authDomain: process.env.FIREBASE_AUTH_DOMAIN || "gen-lang-client-0069959521.firebaseapp.com",
    projectId: process.env.FIREBASE_PROJECT_ID || "gen-lang-client-0069959521",
    storageBucket: process.env.FIREBASE_STORAGE_BUCKET || "gen-lang-client-0069959521.firebasestorage.app",
    databaseId: process.env.FIREBASE_DATABASE_ID || "ai-studio-android-finanzas-a503047c-097a-4e0e-8367-589ad2a6d643",
  });
};
