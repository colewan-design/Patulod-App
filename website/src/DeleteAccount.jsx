import { useEffect, useRef, useState } from "react";

const SUPPORT_EMAIL = "support@omaykan.com";

async function api(path, { token, ...options } = {}) {
  let response;
  try {
    response = await fetch(`/api/v1/${path}`, {
      ...options,
      credentials: "omit",
      headers: {
        Accept: "application/json",
        "Content-Type": "application/json",
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
    });
  } catch {
    throw new Error("Couldn’t reach Komyuter. Check your connection and try again.");
  }
  const body = await response.json().catch(() => null);
  if (response.ok && (body || response.status === 204)) return body;
  if (response.status === 429) throw new Error("Too many attempts. Wait a minute and try again.");
  throw new Error(body?.message ?? "Something went wrong. Try again.");
}

const post = (path, data) => api(path, { method: "POST", body: JSON.stringify(data) });

/**
 * komyuter.com/delete-account, the link Google Play asks for: the same deletion
 * as in the apps, for someone who no longer has one installed. An emailed code
 * proves the address is theirs.
 */
export default function DeleteAccount() {
  const [step, setStep] = useState("email");
  const [email, setEmail] = useState("");
  const [code, setCode] = useState("");
  const [busy, setBusy] = useState(false);
  const [problem, setProblem] = useState(null);
  const heading = useRef(null);

  useEffect(() => {
    document.title = "Delete your account — Komyuter";
  }, []);

  useEffect(() => {
    if (step === "deleted" || step === "none") heading.current?.focus();
  }, [step]);

  async function attempt(event, action) {
    event.preventDefault();
    setBusy(true);
    setProblem(null);
    try {
      await action();
    } catch (error) {
      setProblem(error.message);
    } finally {
      setBusy(false);
    }
  }

  const sendCode = (event) =>
    attempt(event, async () => {
      await post("auth/email-code", { email });
      setCode("");
      setStep("code");
    });

  const deleteAccount = (event) =>
    attempt(event, async () => {
      const { token, is_new: isNew } = await post("auth/verify", { email, code, device_name: "Account deletion page" });
      try {
        await api("me", { method: "DELETE", token });
      } catch (error) {
        // The code is spent: sign this page out again and let them start over.
        await api("auth/logout", { method: "POST", token }).catch(() => {});
        setStep("email");
        throw error;
      }
      // Signing in creates an account for an unknown address, so that one is gone again too.
      setStep(isNew ? "none" : "deleted");
    });

  return (
    <main className="account-page">
      <a className="brand" href="/" aria-label="Komyuter home">
        <img src="/assets/patulod-mark.svg" alt="" />
        <span>KOMYUTER</span>
      </a>

      {step === "deleted" || step === "none" ? (
        <section role="status">
          <h1 ref={heading} tabIndex={-1}>{step === "deleted" ? "Your account is deleted." : "There’s no account to delete."}</h1>
          <p>{step === "deleted" ? "You’re signed out of both Komyuter apps." : `No Komyuter account uses ${email}. If you signed up with another address, try that one.`}</p>
          {step === "none" ? (
            <button className="button button--dark" type="button" onClick={() => setStep("email")}>Try another email</button>
          ) : null}
        </section>
      ) : (
        <>
          <h1>Delete your Komyuter account</h1>
          <p>This covers both the customer and rider apps, and can’t be undone.</p>
          <h2>What’s deleted</h2>
          <p>Your name, email, number, photo, saved places and messages, the details of errands you posted, and any rider application with its documents.</p>
          <h2>What’s kept</h2>
          <p>Errands you were part of stay in the other person’s history without your name, and so do ratings. An errand someone reported keeps its details for Komyuter to review.</p>

          {step === "email" ? (
            <form onSubmit={sendCode}>
              <label htmlFor="account-email">Your account’s email address</label>
              <input id="account-email" type="email" autoComplete="email" maxLength={254} required value={email} onChange={(event) => setEmail(event.target.value)} />
              {problem ? <p className="account-problem" role="alert">{problem}</p> : null}
              <button className="button button--dark" type="submit" disabled={busy}>{busy ? "Sending…" : "Email me a code"}</button>
            </form>
          ) : (
            <form onSubmit={deleteAccount}>
              <label htmlFor="account-code">The 6-digit code we sent to {email}</label>
              <input id="account-code" inputMode="numeric" autoComplete="one-time-code" pattern="[0-9]{6}" maxLength={6} title="6 digits" autoFocus required value={code} onChange={(event) => setCode(event.target.value)} />
              {problem ? <p className="account-problem" role="alert">{problem}</p> : null}
              <button className="button button--danger" type="submit" disabled={busy}>{busy ? "Deleting…" : "Delete my account"}</button>
              <button className="account-back" type="button" disabled={busy} onClick={() => { setProblem(null); setStep("email"); }}>Use another email or get a new code</button>
            </form>
          )}
          <p className="account-help">Can’t get into your email? Write to <a href={`mailto:${SUPPORT_EMAIL}`}>{SUPPORT_EMAIL}</a>.</p>
        </>
      )}
    </main>
  );
}
