/* ======================================================================
   BULUT: akkaunt va hisobni bulutda saqlash
   - Akkaunt: Firebase Authentication (Google yoki pochta + parol bilan kirish)
   - Bulutdagi hisob: Cloud Firestore, har bir foydalanuvchiga bitta hujjat: users/{uid}
       holat       — sayt holati (JSON matn ko‘rinishida), faqat Pro foydalanuvchida yoziladi
       pro         — true bo‘lsa, Pro sotib olingan (Android ilovasida, Google Play orqali)
       proSana     — Pro qachon ochilgani
       yangilangan — oxirgi yozilgan vaqt (server vaqti)
   Kim nimani o‘qiy olishi firestore.rules faylida: har kim faqat o‘z hujjatini ko‘radi.

   Bu fayldan esbuild yordamida bitta bulut.js yig‘iladi (bulut/qurish.sh).
   index.html uni kerak bo‘lganda import() bilan yuklaydi: internet bo‘lmasa,
   sanash baribir ishlayveradi, faqat akkaunt qismi ochilmaydi.
   ====================================================================== */
import { initializeApp } from "firebase/app";
import {
  getAuth, initializeAuth, indexedDBLocalPersistence, browserLocalPersistence,
  onAuthStateChanged, signInWithEmailAndPassword, createUserWithEmailAndPassword,
  updateProfile, sendPasswordResetEmail, GoogleAuthProvider, signInWithPopup,
  signInWithCredential, signOut, deleteUser, connectAuthEmulator
} from "firebase/auth";
import {
  getFirestore, doc, getDoc, setDoc, deleteDoc, serverTimestamp, connectFirestoreEmulator
} from "firebase/firestore/lite";

let auth = null;
let db = null;

/* Firebase'ni ishga tushiradi.
   ilovada — Android ilovasi ichida: Google bilan kirish ilovaning o‘zida bo‘ladi,
             shuning uchun brauzer oynasi (popup) qismi yuklanmaydi.
   emulyator — faqat sinash uchun: kompyuterdagi Firebase emulyatoriga ulanadi. */
export function boshlash(sozlama, { ilovada = false, emulyator = false } = {}) {
  const ilova = initializeApp(sozlama);
  auth = ilovada
    ? initializeAuth(ilova, { persistence: [indexedDBLocalPersistence, browserLocalPersistence] })
    : getAuth(ilova);
  auth.languageCode = "uz";
  db = getFirestore(ilova);
  if (emulyator) {
    connectAuthEmulator(auth, "http://127.0.0.1:9099", { disableWarnings: true });
    connectFirestoreEmulator(db, "127.0.0.1", 8080);
  }
}

/* Foydalanuvchi haqidagi kerakli ma’lumotlar (sayt shu ko‘rinishda ishlaydi) */
function korinish(u) {
  if (!u) return null;
  return {
    uid: u.uid,
    ism: u.displayName || "",
    email: u.email || "",
    rasm: u.photoURL || "",
    usul: u.providerData.some(p => p.providerId === "google.com") ? "google" : "pochta",
    kirganVaqt: Date.parse(u.metadata.lastSignInTime || "") || 0
  };
}

/* Kirish/chiqishni kuzatadi: har o‘zgarishda cb(foydalanuvchi yoki null) chaqiriladi */
export function kuzat(cb) {
  return onAuthStateChanged(auth, u => cb(korinish(u)));
}

export function joriy() {
  return korinish(auth && auth.currentUser);
}

/* Pochta va parol bilan kirish */
export async function pochtaBilanKirish(email, parol) {
  const natija = await signInWithEmailAndPassword(auth, email, parol);
  return korinish(natija.user);
}

/* Yangi akkaunt ochish (pochta + parol, ixtiyoriy ism) */
export async function pochtaBilanRoyxat(email, parol, ism) {
  const natija = await createUserWithEmailAndPassword(auth, email, parol);
  if (ism) await updateProfile(natija.user, { displayName: ism });
  return korinish(auth.currentUser);
}

/* Parolni tiklash: pochtaga havola yuboriladi */
export async function parolniTiklash(email) {
  await sendPasswordResetEmail(auth, email);
}

/* Saytda: Google bilan kirish oynasi */
export async function googleOyna() {
  const provayder = new GoogleAuthProvider();
  provayder.setCustomParameters({ prompt: "select_account" });
  const natija = await signInWithPopup(auth, provayder);
  return korinish(natija.user);
}

/* Android ilovasida: ilova Google'dan olgan kalit (ID token) bilan kirish */
export async function googleToken(idToken) {
  const natija = await signInWithCredential(auth, GoogleAuthProvider.credential(idToken));
  return korinish(natija.user);
}

export async function chiqish() {
  await signOut(auth);
}

/* Foydalanuvchining bulutdagi hujjati (yo‘q bo‘lsa null) */
export async function hujjatniOl(uid) {
  const surat = await getDoc(doc(db, "users", uid));
  return surat.exists() ? surat.data() : null;
}

/* Hujjatga yozadi (bor maydonlar saqlanib qoladi) */
export async function hujjatniYoz(uid, malumot) {
  await setDoc(doc(db, "users", uid), { ...malumot, yangilangan: serverTimestamp() }, { merge: true });
}

/* Pro sotib olinganini akkauntga yozadi: shunda saytda ham Pro ochiladi */
export async function proniYoz(uid) {
  await setDoc(doc(db, "users", uid), { pro: true, proSana: serverTimestamp(), yangilangan: serverTimestamp() }, { merge: true });
}

/* Akkauntni butunlay o‘chiradi: avval bulutdagi hisob, keyin akkauntning o‘zi */
export async function akkauntniOchir() {
  const u = auth.currentUser;
  if (!u) return;
  await deleteDoc(doc(db, "users", u.uid));
  await deleteUser(u);
}
