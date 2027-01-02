const { test } = require("node:test");
const assert = require("node:assert/strict");
const { listenForVisits, listenForRequests, listenForOks, listenForJoinRequests } = require("./listen");

const NOW = 1_800_000_000_000;
const visit = (at, status = "SENT") => ({ status, createdAt: { toMillis: () => at } });

function setup({ saved = null, tell } = {}) {
  const queries = [];
  const db = {
    collection: () => ({
      where: (_field, _op, from) => ({
        orderBy: () => ({
          onSnapshot: (next, error) => {
            const query = { from: from.toMillis(), next, error, stopped: false };
            queries.push(query);
            return () => { query.stopped = true; };
          },
        }),
      }),
    }),
  };
  const store = { value: saved, read: () => store.value, write: (until) => { store.value = until; } };
  const told = [];
  const errors = [];
  const listener = listenForVisits({
    db, store, now: () => NOW, retryDelays: [1, 1],
    tell: tell ?? (async (id) => told.push(id)),
    onError: (error) => errors.push(error.message),
  });
  const arrive = async (docs, type = "added") => {
    queries.at(-1).next({ docChanges: () => Object.entries(docs).map(([id, data]) => ({ type, doc: { id, data: () => data } })) });
    await listener.idle();
  };
  return { queries, store, told, errors, listener, arrive };
}

test("a new visit is told once, a change of it or one that was opened is not", async () => {
  const { told, store, arrive, listener } = setup();
  await arrive({ a: visit(NOW + 1) });
  await arrive({ a: visit(NOW + 1, "SEEN") }, "modified");
  await arrive({ b: visit(NOW + 2, "SEEN") });
  listener.renew();
  await arrive({ a: visit(NOW + 1), c: visit(NOW + 3) });
  assert.deepEqual(told, ["a", "c"]);
  assert.equal(store.value, NOW + 3);
});

test("the first start leaves old visits alone, a later one makes up for a day at most", () => {
  assert.equal(setup().queries[0].from, NOW - 60_000);
  assert.equal(setup({ saved: NOW - 3_600_000 }).queries[0].from, NOW - 3_660_000);
  assert.equal(setup({ saved: 5 }).queries[0].from, NOW - 24 * 3_600_000 - 60_000);
});

test("a failed try is repeated, and one visit that never works does not hold up the next", async () => {
  const tries = [];
  const { arrive, errors, store } = setup({
    tell: async (id) => {
      tries.push(id);
      if (id === "bad" || tries.length === 1) throw new Error("down");
    },
  });
  await arrive({ a: visit(NOW + 1), bad: visit(NOW + 2), c: visit(NOW + 3) });
  assert.deepEqual(tries, ["a", "a", "bad", "bad", "bad", "c"]);
  assert.equal(errors.length, 4);
  assert.equal(store.value, NOW + 3);
});

test("a listener that broke starts again", (t) => {
  t.mock.timers.enable({ apis: ["setTimeout"] });
  const { queries, errors } = setup();
  queries[0].error(new Error("gone"));
  t.mock.timers.tick(30_000);
  assert.equal(queries.length, 2);
  assert.ok(queries[0].stopped);
  assert.deepEqual(errors, ["gone"]);
});

test("a friend request is told once to the one who was asked, and again only if it was sent again", async () => {
  let next;
  const db = { collectionGroup: (name) => ({ onSnapshot: (on) => { assert.equal(name, "friendRequests"); next = on; return () => {}; } }) };
  const told = [];
  const store = { value: null, read: () => store.value, write: (until) => { store.value = until; } };
  const listener = listenForRequests({
    db, store, now: () => NOW, onError: (error) => { throw error; },
    tell: async (_key, request) => told.push(`${request.fromUid} > ${request.recipientUid} ${request.createdAt.toMillis() - NOW}`),
  });
  const arrive = async (from, to, at, type = "added") => {
    const ref = { path: `users/${to}/friendRequests/${from}`, parent: { parent: { id: to } } };
    next({ docChanges: () => [{ type, doc: { id: from, ref, data: () => ({ fromUid: from, createdAt: { toMillis: () => at } }) } }] });
    await listener.idle();
  };
  await arrive("old", "me", NOW - 3_600_000);
  await arrive("mia", "me", NOW + 1);
  await arrive("mia", "leo", NOW + 2);
  await arrive("mia", "me", NOW + 1, "removed");
  await arrive("mia", "me", NOW + 1);
  await arrive("mia", "me", NOW + 9);
  assert.deepEqual(told, ["mia > me 1", "mia > leo 2", "mia > me 9"]);
  assert.equal(store.value, NOW + 9);
});

test("everybody in a family who says they are fine is told once each time, other changes of the card are not", async () => {
  let next;
  const query = { orderBy: () => query, onSnapshot: (on) => { next = on; return () => {}; } };
  const db = { collection: (name) => { assert.equal(name, "familyMembers"); return { where: () => query }; } };
  const told = [];
  const store = { value: null, read: () => store.value, write: (until) => { store.value = until; } };
  const listener = listenForOks({
    db, store, now: () => NOW, onError: (error) => { throw error; },
    tell: async (_key, card) => told.push(`${card.uid} ${card.createdAt.toMillis() - NOW}`),
  });
  const arrive = async (uid, at, type) => {
    const doc = { id: `FAM_${uid}`, data: () => ({ uid, okAt: { toMillis: () => at }, createdAt: { toMillis: () => 5 } }) };
    next({ docChanges: () => [{ type, doc }] });
    await listener.idle();
  };
  await arrive("gran", NOW + 1, "added");
  await arrive("gran", NOW + 1, "modified"); // a new picture
  await arrive("gran", NOW + 90_000, "modified");
  await arrive("mia", NOW + 90_001, "added");
  await arrive("mia", NOW + 90_001, "removed");
  assert.deepEqual(told, ["gran 1", "gran 90000", "mia 90001"]);
});

test("a request to join is told with the code of the family", async () => {
  let next;
  const db = { collectionGroup: (name) => ({ onSnapshot: (on) => { assert.equal(name, "joinRequests"); next = on; return () => {}; } }) };
  const told = [];
  const listener = listenForJoinRequests({
    db, store: { read: () => null, write: () => {} }, now: () => NOW, onError: (error) => { throw error; },
    tell: async (_key, request) => told.push([request.familyCode, request.fromUid]),
  });
  const ref = { path: "families/AHMET234/joinRequests/mia", parent: { parent: { id: "AHMET234" } } };
  next({ docChanges: () => [{ type: "added", doc: { id: "mia", ref, data: () => ({ fromUid: "mia", createdAt: { toMillis: () => NOW + 1 } }) } }] });
  await listener.idle();
  assert.deepEqual(told, [["AHMET234", "mia"]]);
});
