/* The account and sync, seen from the page (window.CTAccount). The computer's own server talks to the cloud
   (cloud-client.mjs); this asks it, decides when to sync and shows the dialog. Without a cloud nothing starts
   and `available()` stays false, so the app shows no trace of it.

   create(ctx) -> { start(), available(), open(), changed() }
     ctx.show(title, html)   opens the app's dialog and returns its body
     ctx.idle()              true when the library may be replaced (no attempt running, nothing unsaved)
     ctx.refresh()           reads the library again after changes from another device
     ctx.toast(text, error)  ctx.icon(name)  ctx.esc(text) */
(function (root) {
  "use strict";
  const SETTLE = 4000, EVERY = 5 * 60e3;
  function create(ctx) {
    const { esc, icon } = ctx;
    let status = { available: false }, timer = 0, body = null, late = false;
    async function call(action, values = {}) {
      const res = await fetch(`/api/cloud/${action}`, { method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify(values) }), answer = await res.json();
      if (!res.ok) throw Object.assign(new Error(answer.error || "The cloud did not answer."), answer);
      return answer;
    }
    /* ---- when to sync: a moment after a change, on coming back to the page, and now and then ---- */
    const signedIn = () => Boolean(status.email);
    function soon(wait = SETTLE) { if (!signedIn()) return; clearTimeout(timer); timer = setTimeout(() => sync().catch(() => {}), wait); }
    async function sync() {
      clearTimeout(timer);
      try { const done = await call("sync"); status = { ...status, at: done.at, error: done.error }; late ||= done.changed; await settle(); }
      catch (error) { status = { ...status, error: error.message, ...(error.code === "signin" ? { email: null } : {}) }; throw error; }
      finally { soon(EVERY); paintState(); }
    }
    /* What came from elsewhere waits until the person is not in the middle of something. */
    async function settle() { if (!late) return; if (!ctx.idle()) { setTimeout(settle, 1500); return; } late = false; await ctx.refresh(); }

    /* ---- the dialog ---- */
    const on = (selector, type, act) => body.querySelector(selector)?.addEventListener(type, act);
    const fail = (error) => { const line = body.querySelector(".account-error"); if (line) line.textContent = error.message; };
    const busy = async (button, work) => { button.disabled = true; fail({ message: "" }); try { await work(); } catch (error) { fail(error); } finally { button.disabled = false; } };
    const ERROR = '<p class="account-error" role="alert"></p>';
    const ago = (at) => { const minutes = Math.round((Date.now() - new Date(at)) / 60e3); return minutes < 1 ? "just now" : new Intl.RelativeTimeFormat("en", { numeric: "auto" }).format(...(minutes < 60 ? [-minutes, "minute"] : minutes < 1440 ? [-Math.round(minutes / 60), "hour"] : [-Math.round(minutes / 1440), "day"])); };

    /* The dialog may be open already, and then `autofocus` does nothing. */
    function show(title, html) { body = ctx.show(title, html); const field = body.querySelector("[autofocus]"); setTimeout(() => field?.focus()); }
    function askEmail({ title, lead, button, send, then, value = "" }) {
      show(title, `<form class="account-form"><p class="account-lead">${lead}</p><input class="account-email" name="email" type="email" autocomplete="email" inputmode="email" placeholder="you@example.com" aria-label="Email" value="${esc(value)}" required autofocus>${ERROR}<button class="btn btn-dark" type="submit">${button}</button></form>`);
      on("form", "submit", (event) => { event.preventDefault(); const email = event.target.elements.email.value.trim(); busy(event.submitter || body.querySelector("button"), async () => { let wait; try { ({ wait } = await send(email)); } catch (error) { if (error.code !== "wait") throw error; wait = error.wait; } then(email, wait); }); });
    }
    /* Six figures: one real field under six painted places, so pasting, autofill and screen readers just work. */
    function askCode({ title, email, note = "", wait, again, check }) {
      show(title, `<form class="account-form"><p class="account-lead">We sent a code to <strong>${esc(email)}</strong>.${note}</p><label class="account-code"><input name="code" inputmode="numeric" autocomplete="one-time-code" maxlength="7" aria-label="Six digit code" autofocus>${"<i></i>".repeat(6)}</label>${ERROR}<button class="account-again" type="button"></button></form>`);
      const field = body.querySelector("input"), cells = [...body.querySelectorAll("i")], resend = body.querySelector(".account-again");
      const paint = () => cells.forEach((cell, i) => { cell.textContent = field.value[i] || ""; cell.classList.toggle("is-next", i === Math.min(5, field.value.length)); });
      const tell = (error) => { field.value = ""; paint(); fail(error); field.focus(); };
      field.addEventListener("input", async () => {
        field.value = field.value.replace(/\D/g, "").slice(0, 6); paint();
        if (field.value.length < 6) return;
        field.disabled = true;
        try { await check(field.value); } catch (error) { field.disabled = false; tell(error); }
      });
      let left = wait;
      const count = () => { if (!resend.isConnected) return; resend.disabled = left > 0; resend.textContent = left > 0 ? `New code in ${left} s` : "Send a new code"; if (left-- > 0) setTimeout(count, 1000); };
      resend.onclick = () => busy(resend, async () => { ({ wait: left } = await again()); }).then(count);
      paint(); count(); on("form", "submit", (event) => event.preventDefault());
    }
    function signIn(value) {
      const send = (email) => call("code", { email });
      askEmail({ title: "Sync", lead: "Your solves on every device. No password: we send you a code.", button: "Continue", value, send, then: (email, wait) => askCode({ title: "Sync", email, wait, again: () => send(email), check: async (code) => {
        const answer = await call("verify", { email, code });
        status = { ...status, email: answer.account.email, error: null };
        account(answer); sync().catch(() => {});
      } }) });
    }
    const size = (bytes) => bytes >= 2 ** 30 ? `${(bytes / 2 ** 30).toFixed(1)} GB` : `${Math.round(bytes / 2 ** 20)} MB`;
    function stateLine() { return status.error ? `<span class="is-late">${esc(status.error)}</span>` : status.at ? `Synced ${ago(status.at)}` : "Syncing…"; }
    function paintState() { const line = body?.isConnected && body.querySelector(".account-state"); if (line) line.innerHTML = stateLine(); }
    function account({ account: mine, devices }) {
      const { videos } = mine;
      show("Account", `<div class="account-home"><div class="account-who"><strong>${esc(mine.email)}</strong><span class="account-state">${stateLine()}</span></div><button class="icon-btn" data-do="sync" aria-label="Sync now" title="Sync now">${icon("reset")}</button></div>${videos.limit ? `<div class="account-room"><span>Recordings</span><i style="--part:${Math.min(1, videos.bytes / videos.limit)}"></i><span>${size(videos.bytes)} of ${size(videos.limit)}</span></div>` : ""}<ul class="account-devices">${devices.map((device) => `<li><span>${esc(device.device)}</span><small>${device.current ? "this one" : ago(device.seen)}</small>${device.current ? "" : `<button class="icon-btn" data-device="${esc(device.id)}" aria-label="Sign out ${esc(device.device)}" title="Sign out">${icon("close")}</button>`}</li>`).join("")}</ul>${ERROR}<div class="account-more"><button data-do="email">Change address</button><button data-do="leave">Sign out</button><button data-do="delete" class="is-danger">Delete account</button></div>`);
      const again = async () => account(await call("account"));
      on('[data-do="sync"]', "click", (event) => busy(event.currentTarget, async () => { event.currentTarget?.classList.add("is-turning"); await sync(); await again(); }));
      for (const button of body.querySelectorAll("[data-device]")) button.onclick = () => busy(button, async () => { await call("device", { id: button.dataset.device }); await again(); });
      on('[data-do="leave"]', "click", (event) => busy(event.currentTarget, async () => { await call("leave"); status = { available: true, email: null }; signIn(); }));
      on('[data-do="email"]', "click", () => askEmail({ title: "Change address", lead: "Where should the codes go from now on?", button: "Continue", send: (email) => call("email", { email }), then: (email, wait) => askCode({ title: "Change address", email, wait, again: () => call("email", { email }), check: async (code) => { const answer = await call("emailVerify", { email, code }); status.email = answer.account.email; account(answer); } }) }));
      on('[data-do="delete"]', "click", (event) => busy(event.currentTarget, async () => {
        let wait; try { ({ wait } = await call("deleteCode")); } catch (error) { if (error.code !== "wait") throw error; wait = error.wait; }
        askCode({ title: "Delete account", email: mine.email, note: " Typing it deletes the account and everything stored with it. What is on your devices stays.", wait, again: () => call("deleteCode"), check: async (code) => { await call("deleteAccount", { code }); status = { available: true, email: null }; ctx.close(); ctx.toast("Your account is gone. Your solves are still here."); } });
      }));
    }
    return {
      async start() {
        try { status = await (await fetch("/api/cloud")).json(); } catch { return; }
        if (!status.available) return;
        addEventListener("visibilitychange", () => { if (document.visibilityState === "visible") soon(300); });
        addEventListener("online", () => soon(300));
        soon(300);
      },
      available: () => status.available,
      signedIn, changed: () => soon(),
      async open() {
        if (!signedIn()) { signIn(); return; }
        try { account(await call("account")); }
        catch (error) { if (error.code === "signin") { status.email = null; signIn(); } else ctx.toast(error.message, true); }
      },
    };
  }
  root.CTAccount = { create };
})(globalThis);
