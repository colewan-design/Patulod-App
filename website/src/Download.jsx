import { useEffect, useState } from "react";
import { post } from "./api.js";
import apps from "./apps.json"; // Written by deploy/publish-apps.sh.

const SUPPORT_EMAIL = "support@omaykan.com";

const versions = [
  {
    key: "customer",
    name: "Komyuter",
    who: "For customers",
    text: "Post an errand, compare riders’ offers and choose one.",
    action: "Download for Android",
  },
  {
    key: "rider",
    name: "Komyuter Rider",
    who: "For riders",
    text: "Apply with your license and OR/CR. Once you’re approved, send offers and keep the whole fee.",
    action: "Download the rider app",
    paused: true, // Not offered for now: remove this line to bring the download back.
  },
];

/** komyuter.com/download: both apps as files, until they're on Google Play. */
export default function Download() {
  useEffect(() => {
    document.title = "Download the apps — Komyuter";
  }, []);

  return (
    <main className="account-page download-page">
      <a className="brand" href="/" aria-label="Komyuter home">
        <img src="/assets/patulod-mark.svg" alt="" />
        <span>KOMYUTER</span>
      </a>

      <h1>Get Komyuter on your phone</h1>
      <p>For Android 8 or newer, in Baguio City and La Trinidad. The apps aren’t on Google Play yet, so you install them from here.</p>

      <div className="download-qr">
        <img src="/assets/download-qr.svg" alt="QR code for komyuter.com/download" width="132" height="132" />
        <p><strong>On a computer?</strong> Point your phone’s camera at this code to open this page there.</p>
      </div>

      <div className="download-apps">
        {versions.map(({ key, name, who, text, action, paused }) => (
          <section className={`download-app download-app--${key}`} id={key} key={key}>
            <p className="download-who">{who}</p>
            <h2>{name}</h2>
            <p>{text}</p>
            {paused ? <small>Not available to download right now.</small> : (
              <>
                <a className={`button ${key === "rider" ? "button--outline" : "button--primary"}`} href={`/downloads/${apps[key].file}`} download>{action}</a>
                <small>Version {apps.version} · {Math.round(apps[key].bytes / 1_000_000)} MB</small>
              </>
            )}
          </section>
        ))}
      </div>

      <h2>How to install it</h2>
      <ol>
        <li>Tap the download button on your Android phone. If your browser warns about this type of file, choose to keep it.</li>
        <li>Open the file when it has downloaded. It’s also in your phone’s Downloads folder.</li>
        <li>If your phone asks, allow your browser to install apps. You can switch that off again afterwards.</li>
        <li>Tap Install. If Google Play Protect offers to scan the app first, let it.</li>
      </ol>
      <p>Only install Komyuter from this page. From version 0.3.0 on, the app tells you when there’s a new version and installs it for you. If yours is older, download it here once more: you stay signed in.</p>

      <h2>Rather wait for Google Play, or on an iPhone?</h2>
      <WaitingList />

      <p className="account-help">
        Trouble installing? Write to <a href={`mailto:${SUPPORT_EMAIL}`}>{SUPPORT_EMAIL}</a>. By using the apps you agree to
        the <a href="/terms">terms</a>, and our <a href="/privacy">privacy notice</a> applies.
      </p>
    </main>
  );
}

function WaitingList() {
  const [state, setState] = useState("open");
  const [problem, setProblem] = useState(null);

  async function join(event) {
    event.preventDefault();
    const form = new FormData(event.currentTarget);
    setState("sending");
    setProblem(null);
    try {
      await post("early-access", { email: form.get("email"), audience: form.get("audience") });
      setState("joined");
    } catch (error) {
      setProblem(error.message);
      setState("open");
    }
  }

  if (state === "joined") return <p role="status"><strong>You’re on the list.</strong> We’ll email you when there’s news.</p>;

  return (
    <>
      <p>Leave your email and we’ll tell you when Komyuter is on Google Play. There’s no iPhone app yet.</p>
      <form className="download-list" onSubmit={join}>
        <label htmlFor="list-email">Email address</label>
        <input id="list-email" name="email" type="email" autoComplete="email" maxLength={254} required />
        <fieldset>
          <legend className="sr-only">I’m interested as</legend>
          <label><input type="radio" name="audience" value="customer" defaultChecked /> As a customer</label>
          <label><input type="radio" name="audience" value="rider" /> As a rider</label>
        </fieldset>
        {problem ? <p className="account-problem" role="alert">{problem}</p> : null}
        <button className="button button--dark" type="submit" disabled={state === "sending"}>{state === "sending" ? "Joining…" : "Tell me"}</button>
      </form>
    </>
  );
}
