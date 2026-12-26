// Connects the website to the Firebase project that holds accounts and synced data.
// The values come from Firebase console > Project settings > Your apps > Web app.
// They are public by design (firestore.rules decides who may read what). Never put a service
// account key here. Set this to null to hide sign-in and keep everything in the browser.
export const FIREBASE_CONFIG = {
  apiKey: 'AIzaSyAv42RDs2Xl1e9Kx-7dd3M1xq1Ri894ZbY',
  authDomain: 'bd2germany.firebaseapp.com',
  projectId: 'bd2germany',
  appId: '1:950024820280:web:41bfbf3ddd5956a396f8cd',
};

// Shows the reminder email switch on the account page. Set it to false if the daily job stops working
// for longer (README, "Reminder emails"), so that no student waits for emails that never come.
export const REMINDER_EMAILS = true;

// Set by the tests only: { auth: 'http://127.0.0.1:9099', firestore: ['127.0.0.1', 8080] }
export const EMULATORS = null;
