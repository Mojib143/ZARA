import { initializeApp } from "https://www.gstatic.com/firebasejs/11.0.2/firebase-app.js";
import { getAuth, GoogleAuthProvider, signInWithPopup, signOut, onAuthStateChanged } from "https://www.gstatic.com/firebasejs/11.0.2/firebase-auth.js";
import {
  getFirestore,
  collection,
  doc,
  getDoc,
  getDocs,
  updateDoc,
  query,
  limit,
  serverTimestamp
} from "https://www.gstatic.com/firebasejs/11.0.2/firebase-firestore.js";

const PROJECT_ID = "gen-lang-client-0645267696";
const DATABASE_ID = "ai-studio-android-zara-eea75375-2e4b-4816-80c8-159c81822a13";

const signInBtn = document.getElementById("sign-in-btn");
const signOutBtn = document.getElementById("sign-out-btn");
const adminEmailEl = document.getElementById("admin-email");
const dashboardContent = document.getElementById("dashboard-content");
const lockedState = document.getElementById("locked-state");
const configBanner = document.getElementById("config-banner");

let auth, db;
let allUsers = [];

async function loadFirebaseConfig() {
  try {
    const res = await fetch("/__/firebase/init.json");
    if (res.ok) return await res.json();
  } catch (_) {}
  const storedKey = localStorage.getItem("zara_web_api_key");
  const storedAppId = localStorage.getItem("zara_web_app_id");
  if (storedKey && storedAppId) {
    return {
      apiKey: storedKey,
      authDomain: `${PROJECT_ID}.firebaseapp.com`,
      projectId: PROJECT_ID,
      appId: storedAppId
    };
  }
  configBanner.classList.remove("hidden");
  return null;
}

function escapeText(value) {
  const div = document.createElement("div");
  div.textContent = value ?? "";
  return div.textContent;
}

async function verifyAdminAccess(user) {
  if (!user) return false;
  if (user.email === "hfscrv@gmail.com" && user.emailVerified) return true;
  const adminSnap = await getDoc(doc(db, "admins", user.uid));
  return adminSnap.exists();
}

async function refreshDashboard() {
  const [usersSnap, postsSnap, reportsSnap] = await Promise.all([
    getDocs(query(collection(db, "users"), limit(100))),
    getDocs(query(collection(db, "posts"), limit(100))),
    getDocs(query(collection(db, "reports"), limit(100)))
  ]);

  allUsers = usersSnap.docs.map((d) => ({ id: d.id, ...d.data() }));
  const posts = postsSnap.docs.map((d) => ({ id: d.id, ...d.data() }));
  const reports = reportsSnap.docs.map((d) => ({ id: d.id, ...d.data() }));

  document.getElementById("stat-users").textContent = allUsers.length;
  document.getElementById("stat-posts").textContent = posts.filter((p) => p.status === "active").length;
  document.getElementById("stat-reports").textContent = reports.filter((r) => r.status === "pending").length;
  document.getElementById("stat-suspended").textContent = allUsers.filter((u) => u.suspended === true).length;

  renderReports(reports);
  renderUsers(allUsers);
  renderPosts(posts);
}

function renderReports(reports) {
  const container = document.getElementById("reports-list");
  container.replaceChildren();
  if (!reports.length) {
    container.textContent = "No safety reports submitted yet.";
    return;
  }
  reports.forEach((rep) => {
    const row = document.createElement("div");
    row.className = "row-item";

    const meta = document.createElement("div");
    meta.className = "row-meta";
    const h4 = document.createElement("h4");
    h4.textContent = `${escapeText(rep.targetType).toUpperCase()} • ${escapeText(rep.reason)}`;
    const badge = document.createElement("span");
    badge.className = "badge";
    badge.textContent = escapeText(rep.status);
    h4.appendChild(badge);
    const p = document.createElement("p");
    p.textContent = `Target: ${escapeText(rep.targetId)} | Details: ${escapeText(rep.details || "None")}`;
    meta.append(h4, p);

    const actions = document.createElement("div");
    actions.className = "row-actions";

    if (rep.targetType === "post" && rep.status === "pending") {
      const rmBtn = document.createElement("button");
      rmBtn.className = "btn btn-danger";
      rmBtn.textContent = "Remove Post";
      rmBtn.onclick = async () => {
        await updateDoc(doc(db, "posts", rep.targetId), { status: "removed", updatedAt: serverTimestamp() });
        await updateDoc(doc(db, "reports", rep.id), {
          status: "resolved",
          resolvedBy: auth.currentUser.uid,
          updatedAt: serverTimestamp()
        });
        await refreshDashboard();
      };
      actions.appendChild(rmBtn);
    }

    if (rep.status === "pending") {
      const dismissBtn = document.createElement("button");
      dismissBtn.className = "btn btn-ghost";
      dismissBtn.textContent = "Dismiss";
      dismissBtn.onclick = async () => {
        await updateDoc(doc(db, "reports", rep.id), {
          status: "dismissed",
          resolvedBy: auth.currentUser.uid,
          updatedAt: serverTimestamp()
        });
        await refreshDashboard();
      };
      actions.appendChild(dismissBtn);
    }

    row.append(meta, actions);
    container.appendChild(row);
  });
}

function renderUsers(users) {
  const container = document.getElementById("users-list");
  container.replaceChildren();
  users.forEach((u) => {
    const row = document.createElement("div");
    row.className = "row-item";

    const meta = document.createElement("div");
    meta.className = "row-meta";
    const h4 = document.createElement("h4");
    h4.textContent = `${escapeText(u.displayName)} (@${escapeText(u.username)})`;
    if (u.verified) {
      const b = document.createElement("span");
      b.className = "badge";
      b.textContent = "Verified";
      h4.appendChild(b);
    }
    const p = document.createElement("p");
    p.textContent = `Followers: ${u.followersCount || 0} • Posts: ${u.postsCount || 0} • ${u.suspended ? "SUSPENDED" : "Active"}`;
    meta.append(h4, p);

    const actions = document.createElement("div");
    actions.className = "row-actions";

    const verifyBtn = document.createElement("button");
    verifyBtn.className = "btn btn-ghost";
    verifyBtn.textContent = u.verified ? "Remove Badge" : "Verify Creator";
    verifyBtn.onclick = async () => {
      await updateDoc(doc(db, "users", u.id), { verified: !u.verified, updatedAt: serverTimestamp() });
      await refreshDashboard();
    };

    const suspendBtn = document.createElement("button");
    suspendBtn.className = u.suspended ? "btn btn-primary" : "btn btn-danger";
    suspendBtn.textContent = u.suspended ? "Unsuspend" : "Suspend";
    suspendBtn.onclick = async () => {
      await updateDoc(doc(db, "users", u.id), { suspended: !u.suspended, updatedAt: serverTimestamp() });
      await refreshDashboard();
    };

    actions.append(verifyBtn, suspendBtn);
    row.append(meta, actions);
    container.appendChild(row);
  });
}

function renderPosts(posts) {
  const container = document.getElementById("posts-list");
  container.replaceChildren();
  posts.forEach((post) => {
    const row = document.createElement("div");
    row.className = "row-item";

    const meta = document.createElement("div");
    meta.className = "row-meta";
    const h4 = document.createElement("h4");
    h4.textContent = `@${escapeText(post.authorUsername)} • ${escapeText(post.mediaType)}${post.reel ? " (Reel)" : ""}`;
    const p = document.createElement("p");
    p.textContent = `${escapeText((post.caption || "").slice(0, 120))} • Status: ${escapeText(post.status)}`;
    meta.append(h4, p);

    const actions = document.createElement("div");
    actions.className = "row-actions";
    const toggleBtn = document.createElement("button");
    toggleBtn.className = post.status === "removed" ? "btn btn-primary" : "btn btn-danger";
    toggleBtn.textContent = post.status === "removed" ? "Restore" : "Remove";
    toggleBtn.onclick = async () => {
      await updateDoc(doc(db, "posts", post.id), {
        status: post.status === "removed" ? "active" : "removed",
        updatedAt: serverTimestamp()
      });
      await refreshDashboard();
    };

    actions.appendChild(toggleBtn);
    row.append(meta, actions);
    container.appendChild(row);
  });
}

async function boot() {
  const cfg = await loadFirebaseConfig();
  if (!cfg) return;

  const app = initializeApp(cfg);
  auth = getAuth(app);
  db = getFirestore(app, DATABASE_ID);

  signInBtn.onclick = () => signInWithPopup(auth, new GoogleAuthProvider());
  signOutBtn.onclick = () => signOut(auth);
  document.getElementById("refresh-btn").onclick = () => refreshDashboard();

  document.getElementById("user-search").oninput = (e) => {
    const q = e.target.value.trim().toLowerCase();
    renderUsers(
      allUsers.filter(
        (u) =>
          (u.username || "").toLowerCase().includes(q) ||
          (u.displayName || "").toLowerCase().includes(q)
      )
    );
  };

  document.querySelectorAll(".tab-btn").forEach((btn) => {
    btn.onclick = () => {
      document.querySelectorAll(".tab-btn").forEach((b) => b.classList.remove("active"));
      btn.classList.add("active");
      const tab = btn.dataset.tab;
      document.querySelectorAll(".tab-panel").forEach((p) => p.classList.add("hidden"));
      document.getElementById(`tab-${tab}`).classList.remove("hidden");
    };
  });

  onAuthStateChanged(auth, async (user) => {
    if (!user) {
      adminEmailEl.classList.add("hidden");
      signInBtn.classList.remove("hidden");
      signOutBtn.classList.add("hidden");
      dashboardContent.classList.add("hidden");
      lockedState.classList.remove("hidden");
      return;
    }

    const ok = await verifyAdminAccess(user);
    adminEmailEl.textContent = user.email;
    adminEmailEl.classList.remove("hidden");
    signInBtn.classList.add("hidden");
    signOutBtn.classList.remove("hidden");

    if (!ok) {
      dashboardContent.classList.add("hidden");
      lockedState.classList.remove("hidden");
      lockedState.querySelector("p").textContent = "This Google account is not authorized as a ZARA administrator.";
      return;
    }

    lockedState.classList.add("hidden");
    dashboardContent.classList.remove("hidden");
    await refreshDashboard();
  });
}

document.getElementById("save-cfg-btn").onclick = () => {
  const key = document.getElementById("cfg-api-key").value.trim();
  const appId = document.getElementById("cfg-app-id").value.trim();
  if (key && appId) {
    localStorage.setItem("zara_web_api_key", key);
    localStorage.setItem("zara_web_app_id", appId);
    location.reload();
  }
};

boot();
