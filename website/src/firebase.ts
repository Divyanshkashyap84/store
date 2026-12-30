import { initializeApp, getApps, getApp } from "firebase/app";
import { initializeFirestore, getFirestore } from "firebase/firestore";

export const FIRESTORE_DATABASE_ID =
  "ai-studio-android-bajranga-a8d30720-950d-4931-863a-37425ccade8f";

export const STORE_SLUG = "bajrang-vegetable";
export const DEFAULT_BUSINESS_ID = "biz_bajrang_admin";

const firebaseConfig = {
  apiKey: import.meta.env.VITE_FIREBASE_API_KEY || "AIzaSyCMKTjnI0ZoXaLG1SUP66MSPOBIQu6t2yQ",
  authDomain: import.meta.env.VITE_FIREBASE_AUTH_DOMAIN || "gen-lang-client-0321173910.firebaseapp.com",
  projectId: import.meta.env.VITE_FIREBASE_PROJECT_ID || "gen-lang-client-0321173910",
  storageBucket: import.meta.env.VITE_FIREBASE_STORAGE_BUCKET || "gen-lang-client-0321173910.firebasestorage.app",
  messagingSenderId: import.meta.env.VITE_FIREBASE_MESSAGING_SENDER_ID || "1046204154140",
};

const app = getApps().length > 0 ? getApp() : initializeApp(firebaseConfig);

let firestoreInstance: ReturnType<typeof getFirestore>;
try {
  firestoreInstance = initializeFirestore(app, {}, FIRESTORE_DATABASE_ID);
} catch {
  firestoreInstance = getFirestore(app, FIRESTORE_DATABASE_ID);
}

export const db = firestoreInstance;

const WEB_UID_KEY = "bv_web_customer_uid_v1";

export function getOrCreateWebCustomerId(): string {
  try {
    const existing = window.localStorage.getItem(WEB_UID_KEY);
    if (existing && /^[a-zA-Z0-9_-]{8,80}$/.test(existing)) {
      return existing;
    }
    const randomPart =
      typeof crypto !== "undefined" && typeof crypto.randomUUID === "function"
        ? crypto.randomUUID().replace(/-/g, "").slice(0, 18)
        : Math.random().toString(36).slice(2) + Date.now().toString(36);
    const created = `web_${randomPart}`;
    window.localStorage.setItem(WEB_UID_KEY, created);
    return created;
  } catch {
    return `web_${Date.now().toString(36)}`;
  }
}
