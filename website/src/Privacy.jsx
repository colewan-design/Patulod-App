import { useEffect } from "react";

const SUPPORT_EMAIL = "support@omaykan.com";

// The periods here are the ones the server deletes by: backend/config/patulod.php, "retention".
export default function Privacy() {
  useEffect(() => {
    document.title = "Privacy notice — Komyuter";
  }, []);

  const support = <a href={`mailto:${SUPPORT_EMAIL}`}>{SUPPORT_EMAIL}</a>;

  return (
    <main className="account-page">
      <a className="brand" href="/" aria-label="Komyuter home">
        <img src="/assets/patulod-mark.svg" alt="" />
        <span>KOMYUTER</span>
      </a>

      <h1>Privacy notice</h1>
      <p>Komyuter connects customers in Baguio City and La Trinidad with independent riders. This explains what we collect in the customer app, the rider app and this website, who sees it, and when we delete it.</p>
      <p>Last updated 25 December 2026. Komyuter is responsible for the data described here. Questions or requests: {support}.</p>

      <h2>What we collect</h2>
      <ul>
        <li><strong>Your account:</strong> name, email, mobile number, whether you prefer calls or messages, and a profile photo if you add one.</li>
        <li><strong>Errands and rides:</strong> what you ask for, the addresses, landmarks and map pins you enter, fees, offers, messages, photos and ratings, plus places you save.</li>
        <li><strong>Rider applications:</strong> motorcycle details, plate number, license number and expiry date, and photos of your license, OR/CR and face. If the motorcycle isn’t registered to you, also its owner’s signed authorization, so tell the owner you’re sending it.</li>
        <li><strong>Safety:</strong> reports, blocks, warnings, and decisions our administrators make about an account.</li>
        <li><strong>Places we don’t serve yet:</strong> if you pick one, we add to a count for that town. We don’t keep the place or who asked.</li>
        <li><strong>Technical details:</strong> when you last used the app, a notification address for your phone, and server logs that include IP addresses.</li>
        <li><strong>Early access:</strong> your email, and whether you’re interested as a customer or a rider.</li>
      </ul>
      <p>The apps don’t track your location. We only have the places you enter. We don’t handle payments: you pay the rider directly.</p>

      <h2>Why we use it</h2>
      <p>To sign you in, match errands with riders, let both sides coordinate, check who our riders are, handle reports, prevent abuse, and send you updates about your errands. We don’t sell your data or show ads.</p>

      <h2>Who sees it</h2>
      <ul>
        <li><strong>Riders looking for errands</strong> see what you need, your reference photos and the general area. They see the pickup address only when it’s a store or restaurant.</li>
        <li><strong>The rider you choose</strong> sees your first name, photo, and the full addresses and pins.</li>
        <li><strong>Customers</strong> see the first name, photo, motorcycle, plate number and ratings of riders who send them offers.</li>
        <li><strong>Mobile numbers</strong> are shown to the customer and the chosen rider from the moment the rider is chosen until 24 hours after the errand ends. If you choose “message only” in your account, the other person never sees yours.</li>
        <li><strong>Our administrators</strong> can see accounts, errands and rider documents. They can read a conversation only when someone has reported that errand.</li>
        <li><strong>Companies that run parts of the service:</strong> Hostinger (servers and email), Mapbox (maps, address search and routes) and Google Firebase (phone notifications). They may process data outside the Philippines.</li>
        <li><strong>Authorities,</strong> when the law requires it.</li>
      </ul>

      <h2>How long we keep it</h2>
      <ul>
        <li><strong>Errand descriptions, addresses, pins, messages and photos:</strong> 90 days after the errand ends.</li>
        <li><strong>The basic record of an errand</strong> (dates, areas, fees and ratings): 2 years after it ends. Then we remove its link to you.</li>
        <li><strong>Rider document photos:</strong> while you’re an active rider. If you don’t use Komyuter for 90 days, we delete them, and you’d need to apply again to ride. The rest of the application goes 90 days after that.</li>
        <li><strong>Rejected or abandoned rider applications:</strong> 90 days after the decision, or after you were last active.</li>
        <li><strong>Reports, and the errands they’re about:</strong> 1 year after we close the report. <strong>Warnings:</strong> 1 year.</li>
        <li><strong>A suspended rider’s application:</strong> for as long as the suspension lasts.</li>
        <li><strong>Notifications in the app:</strong> 60 days. <strong>Web server logs:</strong> about 14 days.</li>
        <li><strong>The early-access list:</strong> until Komyuter has opened and we’ve told you, or until you ask us to remove you.</li>
        <li><strong>Your account:</strong> until you delete it.</li>
      </ul>
      <p>We also keep a log of what our administrators do. Deleted data can stay in our backups for up to 30 days.</p>

      <h2>Deleting your account</h2>
      <p>You can do it in either app, or on the <a href="/delete-account">account deletion page</a>. Your personal details go straight away. An errand someone reported keeps its details for the period above.</p>

      <h2>Your rights</h2>
      <p>Under the Philippine Data Privacy Act of 2012, you can ask for a copy of your data, correct it, object to how we use it, or have it blocked or deleted. Write to {support}. You can also complain to the National Privacy Commission at <a href="https://privacy.gov.ph">privacy.gov.ph</a>.</p>

      <h2>Changes</h2>
      <p>If we change this notice, we’ll update this page and the date at the top.</p>
    </main>
  );
}
