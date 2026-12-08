// Firestore rules tests for ReFind (issue #21).
// Run: npm test   (starts the Firestore emulator, needs Java 21+ on JAVA_HOME)
//
// Actors: A = owner of a lost item (claimant), B = finder, C = unrelated user.
// Document shapes mirror the Java POJOs serialized with set(pojo).

import {
  assertFails,
  assertSucceeds,
  initializeTestEnvironment,
} from '@firebase/rules-unit-testing';
import {
  and,
  collection,
  doc,
  getDoc,
  getDocs,
  limit,
  or,
  query,
  setDoc,
  updateDoc,
  where,
  writeBatch,
} from 'firebase/firestore';
import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

const RULES = readFileSync(fileURLToPath(new URL('../firestore.rules', import.meta.url)), 'utf8');

let env;
const A = 'userA';
const B = 'userB';
const C = 'userC';

const db = (uid) => env.authenticatedContext(uid).firestore();

function report(id, overrides) {
  return {
    id,
    type: 'LOST',
    reporterId: A,
    reporterName: 'A',
    itemName: 'Dompet hitam',
    category: 'Dompet',
    color: 'Hitam',
    description: null,
    photoUrl: null,
    nfcTagId: null,
    latitude: -7.28,
    longitude: 112.79,
    address: null,
    occurredAt: 1,
    verificationQuestion: null,
    status: 'ACTIVE',
    mlLabels: [],
    dominantColorHex: null,
    createdAt: 1,
    ...overrides,
  };
}

function claim(overrides) {
  return {
    id: 'claim1',
    matchId: 'match1',
    reportId: 'foundB',
    ownerId: A,
    finderId: B,
    attempts: 0,
    answer: 'stiker kucing',
    status: 'PENDING',
    ownerFingerprintVerified: false,
    finderFingerprintVerified: false,
    createdAt: 1,
    ...overrides,
  };
}

const match = {
  id: 'match1',
  lostReportId: 'lostA',
  foundReportId: 'foundB',
  ownerId: A,
  finderId: B,
  itemName: 'Dompet hitam',
  photoUrl: null,
  score: 0.8,
  status: 'NEW',
  createdAt: 1,
};

async function seed(fn) {
  await env.withSecurityRulesDisabled(async (ctx) => fn(ctx.firestore()));
}

before(async () => {
  env = await initializeTestEnvironment({
    projectId: 'demo-refind',
    firestore: { rules: RULES },
  });
});

after(async () => {
  await env.cleanup();
});

beforeEach(async () => {
  await env.clearFirestore();
  await seed(async (s) => {
    await setDoc(doc(s, 'reports/lostA'), report('lostA', { status: 'MATCHED' }));
    await setDoc(doc(s, 'reports/foundB'), report('foundB', {
      type: 'FOUND',
      reporterId: B,
      reporterName: 'B',
      verificationQuestion: 'Ada stiker apa di dalam dompet?',
      status: 'MATCHED',
    }));
    await setDoc(doc(s, 'reports/foundB/private/verification'), { answer: 'stiker kucing' });
    await setDoc(doc(s, 'matches/match1'), match);
    await setDoc(doc(s, 'items/itemA'), {
      id: 'itemA', ownerId: A, name: 'Dompet', category: 'Dompet', color: null,
      description: null, photoUrl: null, nfcTagId: 'TAG123', createdAt: 1,
    });
    await setDoc(doc(s, 'notifications/notifA'), {
      id: 'notifA', userId: A, title: 't', body: 'b', type: 'MATCH', refId: 'foundB',
      read: false, createdAt: 1,
    });
  });
});

describe('16 required cases', () => {
  it('#1 A creates a report with reporterId = A', async () => {
    await assertSucceeds(setDoc(doc(db(A), 'reports/new1'), report('new1')));
  });

  it('#2 A creates a report with reporterId = B', async () => {
    await assertFails(setDoc(doc(db(A), 'reports/new2'), report('new2', { reporterId: B })));
  });

  it('finder can link a found report to another user’s active or matched lost report', async () => {
    await assertSucceeds(setDoc(doc(db(B), 'reports/newFoundFromLost'), report('newFoundFromLost', {
      type: 'FOUND',
      reporterId: B,
      sourceLostReportId: 'lostA',
    })));
  });

  it('finder cannot link a found report to their own lost report', async () => {
    await assertFails(setDoc(doc(db(A), 'reports/newFoundFromOwnLost'), report('newFoundFromOwnLost', {
      type: 'FOUND',
      reporterId: A,
      sourceLostReportId: 'lostA',
    })));
  });

  it("#3 B changes itemName of A's report", async () => {
    await assertFails(updateDoc(doc(db(B), 'reports/lostA'), { itemName: 'Diganti' }));
  });

  it("#4 B changes only the status of A's report to CLAIMED", async () => {
    await assertSucceeds(updateDoc(doc(db(B), 'reports/lostA'), { status: 'CLAIMED' }));
  });

  it('reporter can withdraw their own matched report', async () => {
    await assertSucceeds(updateDoc(doc(db(A), 'reports/lostA'), { status: 'CANCELLED' }));
  });

  it('another user cannot withdraw the reporter’s report', async () => {
    await assertFails(updateDoc(doc(db(B), 'reports/lostA'), { status: 'CANCELLED' }));
  });

  it('reporter cannot withdraw a returned report', async () => {
    await seed((s) => setDoc(doc(s, 'reports/returnedA'), report('returnedA', {
      status: 'RETURNED',
    })));
    await assertFails(updateDoc(doc(db(A), 'reports/returnedA'), { status: 'CANCELLED' }));
  });

  it("#5 non-reporter reads the private verification of someone else's report", async () => {
    // A FOUND report carries the answer, so the private doc sits under B's report:
    // the claimant A and an outsider C must both be refused.
    await assertFails(getDoc(doc(db(A), 'reports/foundB/private/verification')));
    await assertFails(getDoc(doc(db(C), 'reports/foundB/private/verification')));
    // Literal case: B reads the private doc under A's report.
    await assertFails(getDoc(doc(db(B), 'reports/lostA/private/verification')));
  });

  it('#6 B creates a report with verificationAnswer filled', async () => {
    await assertFails(setDoc(doc(db(B), 'reports/new6'), report('new6', {
      type: 'FOUND', reporterId: B, verificationAnswer: 'stiker kucing',
    })));
  });

  it("#7 A claims B's found report with the right answer", async () => {
    await assertSucceeds(setDoc(doc(db(A), 'claims/claim1'), claim()));
  });

  it('claim cannot be created after the found report is withdrawn', async () => {
    await seed((s) => updateDoc(doc(s, 'reports/foundB'), { status: 'CANCELLED' }));
    await assertFails(setDoc(doc(db(A), 'claims/claim1'), claim()));
  });

  it('#8 A claims with a wrong answer', async () => {
    await assertFails(setDoc(doc(db(A), 'claims/claim1'), claim({ answer: 'stiker anjing' })));
  });

  it('#9 A creates a claim directly as APPROVED', async () => {
    await assertFails(setDoc(doc(db(A), 'claims/claim1'), claim({ status: 'APPROVED' })));
  });

  it('#10 A sets the claim to COMPLETED', async () => {
    await seed((s) => setDoc(doc(s, 'claims/claim1'), claim({ status: 'APPROVED' })));
    await assertFails(updateDoc(doc(db(A), 'claims/claim1'), {
      status: 'COMPLETED', finderFingerprintVerified: true,
    }));
  });

  it('#11 B moves the claim APPROVED -> COMPLETED', async () => {
    await seed((s) => setDoc(doc(s, 'claims/claim1'), claim({ status: 'APPROVED' })));
    await assertSucceeds(updateDoc(doc(db(B), 'claims/claim1'), {
      status: 'COMPLETED', finderFingerprintVerified: true,
    }));
  });

  it('#12 C reads the claim / match between A and B', async () => {
    await seed((s) => setDoc(doc(s, 'claims/claim1'), claim()));
    await assertFails(getDoc(doc(db(C), 'claims/claim1')));
    await assertFails(getDoc(doc(db(C), 'matches/match1')));
  });

  it("#13 B reads A's notification", async () => {
    await assertFails(getDoc(doc(db(B), 'notifications/notifA')));
  });

  it("#14 B changes nfcTagId of A's item", async () => {
    await assertFails(updateDoc(doc(db(B), 'items/itemA'), { nfcTagId: 'TAG999' }));
  });

  it('#15 B queries items whereEqualTo nfcTagId (NFC lookup)', async () => {
    await assertSucceeds(getDocs(query(collection(db(B), 'items'),
      where('nfcTagId', '==', 'TAG123'), limit(1))));
  });

  it('#16 A queries claims with only reportId (denied); the new scoped queries pass', async () => {
    await seed((s) => setDoc(doc(s, 'claims/claim1'), claim()));
    // Old ClaimRepository query.
    await assertFails(getDocs(query(collection(db(A), 'claims'), where('reportId', '==', 'foundB'))));
    // New listenClaimForReport: reportId AND (ownerId == uid OR finderId == uid).
    await assertSucceeds(getDocs(query(collection(db(A), 'claims'), and(
      where('reportId', '==', 'foundB'),
      or(where('ownerId', '==', A), where('finderId', '==', A)),
    ))));
    // New completeHandoverByReport (finder): reportId AND finderId == uid.
    await assertSucceeds(getDocs(query(collection(db(B), 'claims'),
      where('reportId', '==', 'foundB'), where('finderId', '==', B))));
  });
});

describe('app flows (regression)', () => {
  it('finder creates a FOUND report + private answer in one batch', async () => {
    const fb = db(B);
    const b = writeBatch(fb);
    b.set(doc(fb, 'reports/newFound'), report('newFound', {
      type: 'FOUND', reporterId: B, verificationQuestion: 'Warna?',
    }));
    b.set(doc(fb, 'reports/newFound/private/verification'), { answer: 'merah' });
    await assertSucceeds(b.commit());
  });

  it("nobody can write the private answer of someone else's report", async () => {
    await assertFails(setDoc(doc(db(A), 'reports/foundB/private/verification'), { answer: 'x' }));
  });

  it('reporter reads their own private answer', async () => {
    await assertSucceeds(getDoc(doc(db(B), 'reports/foundB/private/verification')));
  });

  it('matching: reporter creates a match and marks own report MATCHED', async () => {
    await assertSucceeds(setDoc(doc(db(B), 'matches/match2'), { ...match, id: 'match2' }));
    await assertSucceeds(updateDoc(doc(db(B), 'reports/foundB'), { status: 'MATCHED' }));
  });

  it('matching: C cannot create a match between A and B', async () => {
    await assertFails(setDoc(doc(db(C), 'matches/match3'), { ...match, id: 'match3' }));
  });

  it('dashboard: owner lists matches by ownerId', async () => {
    await assertSucceeds(getDocs(query(collection(db(A), 'matches'), where('ownerId', '==', A))));
  });

  it('detail: scoped best-match query passes for owner, finder and outsider; unscoped fails', async () => {
    const scoped = (uid) => query(collection(db(uid), 'matches'), and(
      where('foundReportId', '==', 'foundB'),
      or(where('ownerId', '==', uid), where('finderId', '==', uid)),
    ));
    await assertSucceeds(getDocs(scoped(A)));
    await assertSucceeds(getDocs(scoped(B)));
    await assertSucceeds(getDocs(scoped(C))); // empty result, but allowed
    await assertFails(getDocs(query(collection(db(A), 'matches'),
      where('foundReportId', '==', 'foundB'))));
  });

  it('"Bukan milikku": owner rejects the match; C cannot', async () => {
    await assertFails(updateDoc(doc(db(C), 'matches/match1'), { status: 'REJECTED' }));
    await assertSucceeds(updateDoc(doc(db(A), 'matches/match1'), { status: 'REJECTED' }));
  });

  it('claim approval batch by owner (claim APPROVED + found report CLAIMED)', async () => {
    await seed((s) => setDoc(doc(s, 'claims/claim1'), claim()));
    const fa = db(A);
    const b = writeBatch(fa);
    b.update(doc(fa, 'claims/claim1'), {
      status: 'APPROVED', ownerFingerprintVerified: true, attempts: 1,
    });
    b.update(doc(fa, 'reports/foundB'), { status: 'CLAIMED' });
    await assertSucceeds(b.commit());
  });

  it('handover batch by finder (claim COMPLETED + report RETURNED + match ACCEPTED)', async () => {
    await seed(async (s) => {
      await setDoc(doc(s, 'claims/claim1'), claim({ status: 'APPROVED' }));
      await updateDoc(doc(s, 'reports/foundB'), { status: 'CLAIMED' });
    });
    const fb = db(B);
    const b = writeBatch(fb);
    b.update(doc(fb, 'claims/claim1'), { status: 'COMPLETED', finderFingerprintVerified: true });
    b.update(doc(fb, 'reports/foundB'), { status: 'RETURNED' });
    b.update(doc(fb, 'matches/match1'), { status: 'ACCEPTED' });
    await assertSucceeds(b.commit());
  });

  it('only the claimant can approve a PENDING claim', async () => {
    await seed((s) => setDoc(doc(s, 'claims/claim1'), claim()));
    await assertFails(updateDoc(doc(db(B), 'claims/claim1'), { status: 'APPROVED' }));
    await assertFails(updateDoc(doc(db(C), 'claims/claim1'), { status: 'APPROVED' }));
  });

  it('claim on own report or with a forged finderId is refused', async () => {
    await assertFails(setDoc(doc(db(B), 'claims/c2'), claim({ id: 'c2', ownerId: B })));
    await assertFails(setDoc(doc(db(A), 'claims/c3'), claim({ id: 'c3', finderId: C })));
  });

  it('notifications: recipient lists + marks read; others cannot read or edit', async () => {
    await assertSucceeds(getDocs(query(collection(db(A), 'notifications'),
      where('userId', '==', A))));
    await assertSucceeds(getDocs(query(collection(db(A), 'notifications'),
      where('userId', '==', A), where('read', '==', false))));
    await assertSucceeds(updateDoc(doc(db(A), 'notifications/notifA'), { read: true }));
    await assertFails(updateDoc(doc(db(B), 'notifications/notifA'), { read: true }));
    await assertFails(getDocs(query(collection(db(B), 'notifications'),
      where('userId', '==', A))));
  });

  it('notifications: any signed-in user can push to another user (known limitation)', async () => {
    await assertSucceeds(setDoc(doc(db(B), 'notifications/n2'), {
      id: 'n2', userId: A, title: 't', body: 'b', type: 'CLAIM', refId: 'foundB',
      read: false, createdAt: 2,
    }));
  });

  it('items: owner updates; B cannot create an item for A', async () => {
    await assertSucceeds(updateDoc(doc(db(A), 'items/itemA'), { nfcTagId: 'itemA' }));
    await assertFails(setDoc(doc(db(B), 'items/itemX'), { id: 'itemX', ownerId: A }));
  });

  it('users: write own profile only', async () => {
    await assertSucceeds(setDoc(doc(db(A), 'users/userA'), { uid: A, name: 'A', email: 'a@x' }));
    await assertFails(setDoc(doc(db(B), 'users/userA'), { uid: A, name: 'B', email: 'b@x' }));
  });

  it('old data: a report still holding a plaintext answer blocks status updates', async () => {
    await seed((s) => setDoc(doc(s, 'reports/legacy'), report('legacy', {
      type: 'FOUND', reporterId: B, verificationAnswer: 'stiker kucing',
    })));
    await assertFails(updateDoc(doc(db(A), 'reports/legacy'), { status: 'CLAIMED' }));
  });
});
