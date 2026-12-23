import { useEffect, useRef, useState } from "react";
import { post } from "./api.js";

const serviceTypes = [
  { label: "Pabili", icon: "bag" },
  { label: "Parcel pickup", icon: "parcel" },
  { label: "Food pickup", icon: "food" },
  { label: "Simple errands", icon: "check" },
];

const trustPoints = [
  { label: "Verified rider applications", icon: "verified" },
  { label: "Addresses stay private until assignment", icon: "lock" },
  { label: "Direct payment between customer and rider", icon: "wallet" },
  { label: "Clear reporting and support", icon: "support" },
];

function Icon({ name, size = 28 }) {
  const common = {
    width: size,
    height: size,
    viewBox: "0 0 24 24",
    fill: "none",
    stroke: "currentColor",
    strokeWidth: 1.8,
    strokeLinecap: "round",
    strokeLinejoin: "round",
    "aria-hidden": true,
  };

  const paths = {
    arrow: <><path d="M5 12h14" /><path d="m13 6 6 6-6 6" /></>,
    pin: <><path d="M20 10c0 5-8 11-8 11S4 15 4 10a8 8 0 1 1 16 0Z" /><circle cx="12" cy="10" r="2.5" /></>,
    bag: <><path d="M5 8h14l-1 13H6L5 8Z" /><path d="M9 8V6a3 3 0 0 1 6 0v2" /></>,
    parcel: <><path d="m4 7 8-4 8 4v10l-8 4-8-4V7Z" /><path d="m4 7 8 4 8-4M12 11v10" /></>,
    food: <><path d="M6 3v7M3.5 3v5.5A1.5 1.5 0 0 0 5 10v11M8.5 3v5.5A1.5 1.5 0 0 1 7 10" /><path d="M16 3c-2 2-2 7 0 9v9M16 12c4 0 5-6 3-9" /></>,
    check: <><rect x="3" y="3" width="18" height="18" rx="4" /><path d="m7.5 12 3 3 6-7" /></>,
    verified: <><circle cx="10" cy="8" r="4" /><path d="M3 21v-2a7 7 0 0 1 10-6.3" /><circle cx="17" cy="16" r="4" /><path d="m15.5 16 1 1 2-2" /></>,
    lock: <><rect x="4" y="9" width="16" height="12" rx="3" /><path d="M8 9V6a4 4 0 0 1 8 0v3" /></>,
    wallet: <><rect x="3" y="5" width="18" height="15" rx="3" /><path d="M3 9h18M16 14h2" /></>,
    support: <><path d="M4 13v-2a8 8 0 0 1 16 0v2" /><path d="M4 13a2 2 0 0 1 2-2h1v6H6a2 2 0 0 1-2-2v-2ZM20 13a2 2 0 0 0-2-2h-1v6h1a2 2 0 0 0 2-2v-2ZM17 19c-1 1.3-2.7 2-5 2" /></>,
    menu: <><path d="M4 7h16M4 12h16M4 17h16" /></>,
    close: <><path d="m6 6 12 12M18 6 6 18" /></>,
  };

  return <svg {...common}>{paths[name]}</svg>;
}

function Brand({ inverse = false }) {
  return (
    <a className={`brand ${inverse ? "brand--inverse" : ""}`} href="#top" aria-label="Komyuter home">
      <img src="/assets/patulod-mark.svg" alt="" />
      <span>KOMYUTER</span>
    </a>
  );
}

function Header() {
  const [open, setOpen] = useState(false);

  useEffect(() => {
    const close = () => setOpen(false);
    window.addEventListener("resize", close);
    return () => window.removeEventListener("resize", close);
  }, []);

  return (
    <header className="site-header">
      <Brand />
      <button className="menu-button" type="button" onClick={() => setOpen((value) => !value)} aria-expanded={open} aria-controls="site-navigation">
        <span className="sr-only">Toggle navigation</span>
        <Icon name={open ? "close" : "menu"} size={24} />
      </button>
      <nav id="site-navigation" className={open ? "site-nav site-nav--open" : "site-nav"} aria-label="Main navigation">
        <a href="#how" onClick={() => setOpen(false)}>How it works</a>
        <a href="#riders" onClick={() => setOpen(false)}>For riders</a>
        <a href="#safety" onClick={() => setOpen(false)}>Safety</a>
      </nav>
    </header>
  );
}

function ActionButton({ children, variant = "primary", onClick, arrow = false }) {
  return (
    <button className={`button button--${variant}`} type="button" onClick={onClick}>
      <span>{children}</span>
      {arrow ? <Icon name="arrow" size={21} /> : null}
    </button>
  );
}

function InterestDialog({ audience, onClose }) {
  const dialogRef = useRef(null);
  const [submitted, setSubmitted] = useState(false);
  const [busy, setBusy] = useState(false);
  const [problem, setProblem] = useState(null);

  useEffect(() => {
    const dialog = dialogRef.current;
    if (dialog && !dialog.open) dialog.showModal();
  }, []);

  async function handleSubmit(event) {
    event.preventDefault();
    const email = new FormData(event.currentTarget).get("email");
    setBusy(true);
    setProblem(null);
    try {
      await post("early-access", { email, audience });
      setSubmitted(true);
    } catch (error) {
      setProblem(error.message);
    } finally {
      setBusy(false);
    }
  }

  const customer = audience === "customer";

  return (
    <dialog className="interest-dialog" ref={dialogRef} onClose={onClose} onCancel={onClose}>
      <button className="dialog-close" type="button" onClick={onClose} aria-label="Close dialog"><Icon name="close" size={22} /></button>
      {submitted ? (
        <div className="dialog-success" role="status">
          <span className="success-mark"><Icon name="check" size={34} /></span>
          <h2>You’re on the list.</h2>
          <p>We’ll share the next Komyuter update for Baguio City and La Trinidad.</p>
          <ActionButton onClick={onClose}>Done</ActionButton>
        </div>
      ) : (
        <form onSubmit={handleSubmit}>
          <p className="dialog-label">{customer ? "For customers" : "For riders"}</p>
          <h2>{customer ? "Be first to post an errand." : "Be first to ride with Komyuter."}</h2>
          <p>Leave your email and we’ll let you know when early access opens.</p>
          <label htmlFor="email">Email address</label>
          <input id="email" name="email" type="email" placeholder="you@example.com" autoComplete="email" required />
          {problem ? <p className="form-problem" role="alert">{problem}</p> : null}
          <button className="button button--primary dialog-submit" type="submit" disabled={busy}>{busy ? "Joining…" : "Join the early list"}</button>
          <small>No spam. Just launch updates. See our <a href="/privacy">privacy notice</a>.</small>
        </form>
      )}
    </dialog>
  );
}

function App() {
  const [dialogAudience, setDialogAudience] = useState(null);
  const openDialog = (audience) => setDialogAudience(audience);

  return (
    <>
      <main>
        <section className="hero" id="top">
          <div className="shell">
            <Header />
            <div className="hero-grid">
              <div className="hero-copy">
                <h1>Your errands,<br />handled by<br />someone nearby.</h1>
                <p>Post what you need, compare offers from local riders, and choose who works for you.</p>
                <div className="hero-actions">
                  <ActionButton onClick={() => openDialog("customer")} arrow>Post an errand</ActionButton>
                  <ActionButton variant="outline" onClick={() => openDialog("rider")}>Become a rider</ActionButton>
                </div>
                <div className="location-line"><Icon name="pin" size={25} /><span>Made for Baguio City &amp; La Trinidad</span></div>
              </div>
              <div className="hero-media" aria-label="Komyuter mobile app preview">
                <div className="hero-media-shape" />
                <img src="/assets/patulod-phones.png" alt="Two phones showing the Komyuter mobile app" fetchPriority="high" />
              </div>
            </div>
          </div>
        </section>

        <section className="process section" id="how">
          <div className="shell">
            <div className="section-heading process-heading">
              <h2>From request to done,<br />you’re in control.</h2>
              <p>One clear flow. You choose the rider and agree on the service fee before the errand begins.</p>
            </div>
            <div className="process-layout">
              <div className="steps" aria-label="How Komyuter works">
                <article className="step step--one">
                  <span className="step-number">1</span>
                  <h3>Post your errand</h3>
                  <p>Tell us what you need, where it starts, and where it’s going.</p>
                </article>
                <article className="step step--two">
                  <span className="step-number">2</span>
                  <h3>Compare rider offers</h3>
                  <p>See each rider’s price, rating, and arrival estimate.</p>
                </article>
                <article className="step step--three">
                  <span className="step-number">3</span>
                  <h3>Choose and coordinate</h3>
                  <p>Pick your rider, chat through the details, and pay them directly.</p>
                </article>
              </div>
              <div className="process-product" aria-hidden="true">
                <img src="/assets/patulod-phones.png" alt="" loading="lazy" />
              </div>
            </div>
            <div className="service-rail">
              {serviceTypes.map((service) => (
                <div className="service-item" key={service.label}>
                  <Icon name={service.icon} size={34} />
                  <span>{service.label}</span>
                </div>
              ))}
              <div className="zero-fee">Komyuter fee ₱0</div>
            </div>
          </div>
        </section>

        <section className="rider-band" id="riders">
          <div className="shell rider-layout">
            <div className="rider-copy">
              <h2>Choose the work.<br />Name your price.<br />Keep it all.</h2>
              <p>Browse nearby errands, send your offer, and keep 100% of the service fee you agree on.</p>
              <ActionButton onClick={() => openDialog("rider")} arrow>Apply as a rider</ActionButton>
            </div>
            <div className="rider-media">
              <div className="rider-ring" aria-hidden="true" />
              <img className="rider-phones" src="/assets/patulod-phones.png" alt="" loading="lazy" />
              <img className="rider-person" src="/assets/patulod-rider.png" alt="A Komyuter rider wearing a lime jacket and carrying a helmet" loading="lazy" />
            </div>
          </div>
        </section>

        <section className="trust section" id="safety">
          <div className="shell trust-layout">
            <h2>Built around<br />choice, clarity,<br />and local trust.</h2>
            <div className="trust-list">
              {trustPoints.map((point) => (
                <div className="trust-row" key={point.label}>
                  <Icon name={point.icon} size={34} />
                  <span>{point.label}</span>
                  <Icon name="arrow" size={24} />
                </div>
              ))}
            </div>
          </div>
        </section>

        <section className="closing-cta">
          <div className="shell closing-layout">
            <div>
              <h2>Something needs doing?</h2>
              <p>Let a local rider help move it along.</p>
            </div>
            <div className="closing-actions">
              <ActionButton variant="dark" onClick={() => openDialog("customer")}>Post an errand</ActionButton>
              <ActionButton variant="light" onClick={() => openDialog("rider")}>Become a rider</ActionButton>
            </div>
          </div>
        </section>
      </main>

      <footer className="site-footer">
        <div className="shell footer-layout">
          <div className="footer-brand-block">
            <Brand inverse />
            <span className="footer-rule" />
            <p>Local errands, handled by local riders.</p>
          </div>
          <div className="footer-links">
            <nav aria-label="Footer navigation">
              <a href="#how">How it works</a>
              <a href="#riders">For riders</a>
              <a href="#safety">Safety</a>
              <a href="/terms">Terms</a>
              <a href="/privacy">Privacy</a>
              <a href="/delete-account">Delete account</a>
            </nav>
            <div className="footer-location"><Icon name="pin" size={19} />Baguio City &amp; La Trinidad</div>
          </div>
        </div>
      </footer>

      {dialogAudience ? <InterestDialog audience={dialogAudience} onClose={() => setDialogAudience(null)} /> : null}
    </>
  );
}

export default App;
