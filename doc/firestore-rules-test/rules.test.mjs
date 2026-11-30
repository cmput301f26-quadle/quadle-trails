// Emulator tests for doc/firestore.rules: notifications, users and other collections (US 03.08.01, 01.09.01).
// OWNER: Aarav (aarav-kapoor-cs) — Identity, Profile & Roles
// Outstanding issues: None currently known.
// AI assistance: Used AI to help write the security rule checks.
// Run from this folder: npm install, then npm test (needs Java for the Firestore emulator).
import { initializeTestEnvironment, assertSucceeds, assertFails } from '@firebase/rules-unit-testing';
import { readFileSync } from 'node:fs';
import { doc, getDoc, setDoc, updateDoc, deleteDoc, addDoc, collection, query, where, orderBy, getDocs, limit } from 'firebase/firestore';

const env = await initializeTestEnvironment({
  projectId: 'demo-trails',
  firestore: { rules: readFileSync('../firestore.rules', 'utf8'), host: '127.0.0.1', port: 8080 },
});

await env.withSecurityRulesDisabled(async (ctx) => {
  const db = ctx.firestore();
  await setDoc(doc(db, 'users/admin-uid'), { roles: ['ENTRANT', 'ADMIN'], activeMode: 'ADMIN' });
  await setDoc(doc(db, 'users/camper-uid'), { roles: ['ENTRANT'], activeMode: 'ENTRANT' });
  await setDoc(doc(db, 'notifications/n1'), { recipient: 'camper-uid', title: 'won', related: { id: 'r1', userId: 'camper-uid' } });
  await setDoc(doc(db, 'notifications/n2'), { recipient: 'other-uid', title: 'lost' });
  await setDoc(doc(db, 'notifications/n3'), { recipient: 'device-entrant-001', title: 'sample' });
  await setDoc(doc(db, 'campsites/c1'), { name: 'Banff' });
});

const camper = env.authenticatedContext('camper-uid').firestore();
const owner = env.authenticatedContext('owner-uid').firestore();
const admin = env.authenticatedContext('admin-uid').firestore();
const anon = env.unauthenticatedContext().firestore();
const notifs = (db) => collection(db, 'notifications');

const checks = [
  ['camper lists own notifications', () => assertSucceeds(getDocs(query(notifs(camper), where('recipient', '==', 'camper-uid'))))],
  ['camper cannot list all notifications', () => assertFails(getDocs(notifs(camper)))],
  ['camper cannot list another user\'s', () => assertFails(getDocs(query(notifs(camper), where('recipient', '==', 'other-uid'))))],
  ['camper cannot get another user\'s by id', () => assertFails(getDoc(doc(camper, 'notifications/n2')))],
  ['camper gets own by id', () => assertSucceeds(getDoc(doc(camper, 'notifications/n1')))],
  ['send-once check: get a missing key', () => assertSucceeds(getDoc(doc(camper, 'notifications/lottery-L1-camper-uid')))],
  ['send-once write: create with a key', () => assertSucceeds(setDoc(doc(camper, 'notifications/lottery-L1-camper-uid'), { recipient: 'camper-uid', title: 'won' }))],
  ['reservation check query with recipient filter', () => assertSucceeds(getDocs(query(notifs(camper), where('related', '==', { id: 'r1', userId: 'camper-uid' }), where('recipient', '==', 'camper-uid'), limit(1))))],
  ['reservation check query WITHOUT recipient filter is refused', () => assertFails(getDocs(query(notifs(camper), where('related', '==', { id: 'r1', userId: 'camper-uid' }), limit(1))))],
  ['admin lists all, newest first (notification log)', () => assertSucceeds(getDocs(query(notifs(admin), orderBy('timestamp', 'desc'))))],
  ['admin gets any by id', () => assertSucceeds(getDoc(doc(admin, 'notifications/n2')))],
  ['owner sends to a camper', () => assertSucceeds(addDoc(notifs(owner), { recipient: 'camper-uid', title: 'Draw date moved' }))],
  ['sent notification cannot be edited', () => assertFails(updateDoc(doc(camper, 'notifications/n1'), { title: 'changed' }))],
  ['sample user lists their notifications', () => assertSucceeds(getDocs(query(notifs(owner), where('recipient', '==', 'device-entrant-001'))))],
  ['signed out cannot read notifications', () => assertFails(getDocs(query(notifs(anon), where('recipient', '==', 'camper-uid'))))],
  ['signed out cannot send', () => assertFails(addDoc(notifs(anon), { recipient: 'camper-uid' }))],
  ['camper deletes own notification', () => assertSucceeds(deleteDoc(doc(camper, 'notifications/n1')))],
  ['other collections: signed in can read and write', () => assertSucceeds(setDoc(doc(camper, 'campsites/c2'), { name: 'Jasper' }))],
  ['other collections: signed out refused', () => assertFails(getDoc(doc(anon, 'campsites/c1')))],
  ['users: new profile as camper only', () => assertSucceeds(setDoc(doc(owner, 'users/owner-uid'), { roles: ['ENTRANT'], activeMode: 'ENTRANT', name: 'O' }))],
  ['users: cannot make yourself admin', () => assertFails(updateDoc(doc(camper, 'users/camper-uid'), { roles: ['ENTRANT', 'ADMIN'] }))],
  ['users: become a host', () => assertSucceeds(updateDoc(doc(camper, 'users/camper-uid'), { roles: ['ENTRANT', 'OWNER'], activeMode: 'OWNER' }))],
  ['users: cannot edit someone else', () => assertFails(updateDoc(doc(owner, 'users/camper-uid'), { name: 'x' }))],
  ['users: admin clears a profile photo (US 03.03.01)', () => assertSucceeds(updateDoc(doc(admin, 'users/camper-uid'), { profileImageUrl: null }))],
  ['users: admin cannot edit anything else', () => assertFails(updateDoc(doc(admin, 'users/camper-uid'), { name: 'x' }))],
  ['users: non-admin cannot clear someone\'s photo', () => assertFails(updateDoc(doc(owner, 'users/camper-uid'), { profileImageUrl: null }))],
];

let failed = 0;
for (const [name, p] of checks) {
  try { await p(); console.log('PASS', name); } catch (e) { failed++; console.log('FAIL', name, '-', e.message.split('\n')[0]); }
}
await env.cleanup();
console.log(failed === 0 ? `ALL ${checks.length} PASSED` : `${failed} FAILED`);
process.exit(failed ? 1 : 0);
