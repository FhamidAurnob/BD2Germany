// Connects the website to the Firebase project that holds accounts and synced data.
// Paste the firebaseConfig object from Firebase console > Project settings > Your apps > Web app.
// These values are public by design (firestore.rules decides who may read what). Never put a
// service account key here. While this is null, sign-in is hidden and nothing leaves the browser.
export const FIREBASE_CONFIG = null;

// Set by the tests only: { auth: 'http://127.0.0.1:9099', firestore: ['127.0.0.1', 8080] }
export const EMULATORS = null;
