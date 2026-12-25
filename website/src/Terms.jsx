import { useEffect } from "react";

const SUPPORT_EMAIL = "support@omaykan.com";

// The limits and periods here are the server's: backend/config/patulod.php, "items", "reports" and "messages".
export default function Terms() {
  useEffect(() => {
    document.title = "Terms — Komyuter";
  }, []);

  const support = <a href={`mailto:${SUPPORT_EMAIL}`}>{SUPPORT_EMAIL}</a>;

  return (
    <main className="account-page">
      <a className="brand" href="/" aria-label="Komyuter home">
        <img src="/assets/patulod-mark.svg" alt="" />
        <span>KOMYUTER</span>
      </a>

      <h1>Terms</h1>
      <p>These are the rules for using Komyuter, in the customer app and the rider app. By creating an account you agree to them and to the <a href="/privacy">privacy notice</a>.</p>
      <p>Last updated 25 December 2026. Questions: {support}.</p>

      <h2>What Komyuter does</h2>
      <p>Komyuter puts customers in Baguio City and La Trinidad in touch with independent riders who run errands and give rides by motorcycle. You post an errand or ask for a ride, riders make offers, and you choose one. The agreement is between you and the rider. Riders are not our employees, and Komyuter doesn’t carry out the errand or give the ride itself.</p>
      <p>What these terms say about an errand also goes for a ride, except where a ride has its own rule.</p>

      <h2>Your account</h2>
      <ul>
        <li>You must be 18 or older, or have your parent’s or guardian’s permission. Give your real name and a mobile number that reaches you.</li>
        <li>One account per person. Keep your sign-in codes to yourself: we never ask for them.</li>
        <li>You can delete your account at any time, in the app or on the <a href="/delete-account">account deletion page</a>.</li>
      </ul>

      <h2>Fees and payment</h2>
      <ul>
        <li>The app may suggest a fee. It’s only a suggestion: the rider quotes, and the fee is the one you accept.</li>
        <li>You pay the rider directly, in cash or by GCash. Komyuter takes no commission, and never holds, processes or checks payments.</li>
        <li>For a Pabili, agree before the rider buys anything on how the items are paid for. The rider keeps the receipt and gives it to you with the change. Riders never have to use their own money.</li>
        <li>Because the money never passes through us, <strong>we can’t give refunds or compensation, or decide who owes whom.</strong> You can still settle it with the other person, or go to your barangay or the courts.</li>
      </ul>

      <h2>Rides</h2>
      <ul>
        <li><strong>Komyuter doesn’t insure rides or passengers.</strong> Ask your rider what their own insurance covers before you get on.</li>
        <li>One passenger, on the motorcycle shown in the app. Check the rider and the plate number first.</li>
        <li>Rider and passenger both wear a helmet for the whole trip. The rider brings one for you. No helmet, no ride.</li>
        <li>Either of you can refuse a ride, or end it somewhere safe, if it doesn’t feel safe.</li>
        <li>Ask for a ride as a ride. A rider can’t take a passenger on any other kind of errand.</li>
      </ul>

      <h2>What an errand can carry</h2>
      <ul>
        <li>Up to 15 kg in total, and about 45 × 45 × 45 cm. It has to fit in a delivery box or bag, and never block the rider’s view or steering.</li>
        <li>Parcels worth up to ₱5,000. <strong>Nothing is insured.</strong></li>
        <li>A Pabili of up to ₱3,000.</li>
        <li>Cooked food, groceries, cakes, documents you could replace, and over-the-counter medicine are fine. Pack them well, and say if something is fragile.</li>
      </ul>
      <p>Not allowed:</p>
      <ul>
        <li>Anything illegal, including drugs and stolen goods</li>
        <li>Weapons, ammunition, fireworks, and flammable or dangerous materials</li>
        <li>Prescription medicine</li>
        <li>Cash, jewellery and bank cards</li>
        <li>Original IDs, passports and land titles</li>
        <li>Alcohol, cigarettes and vapes</li>
        <li>Anything that needs a license, permit or signature the rider can’t give</li>
        <li>Live animals</li>
        <li>People, except the passenger on a ride</li>
      </ul>
      <p>Describe the errand honestly. A rider may look inside before accepting an item, and may refuse anything that breaks these rules or doesn’t look safe.</p>

      <h2>Where we work</h2>
      <p>Pickup and drop-off must both be inside Baguio City or La Trinidad. Errands between the two are fine.</p>

      <h2>If you’re a rider</h2>
      <p>To be approved, and for as long as you ride with Komyuter, you need:</p>
      <ul>
        <li>to be 18 or older</li>
        <li>a motorcycle or scooter</li>
        <li>a valid professional driver’s license that covers motorcycles</li>
        <li>its current OR/CR</li>
        <li>a signed authorization from the owner, if it isn’t registered to you</li>
      </ul>
      <p>You choose which errands to offer on and what to charge. Follow traffic law, wear a helmet, and do the errand yourself on the motorcycle you registered. You’re responsible for your own license, registration, insurance, permits and taxes. If your license or OR/CR lapses, stop riding until it’s renewed.</p>

      <h2>How to treat each other</h2>
      <ul>
        <li>No threats, violence, harassment or discrimination.</li>
        <li>Turn up when you said you would. Cancel only when you must, and say why.</li>
        <li>Pay, and charge, what you agreed.</li>
        <li>Use the other person’s number, address and photos for this errand only. Phone numbers are shown while the errand is under way and for 24 hours after it ends. If someone chose messages only, their number isn’t shown at all.</li>
      </ul>

      <h2>When something goes wrong</h2>
      <p><strong>In an emergency, call 911 first.</strong> Then tell us.</p>
      <p>You can report the other person from the errand in the app. We aim to look at safety and harassment reports the same day, and at others within 3 days. We may read the conversation on a reported errand.</p>
      <p>Depending on what we find, we may warn someone, cancel an errand, or suspend an account:</p>
      <ul>
        <li><strong>At once,</strong> for threats, violence, theft, harassment, illegal items or a fake identity.</li>
        <li><strong>After three confirmed smaller problems in 90 days,</strong> such as not showing up. The first two get a warning.</li>
      </ul>
      <p>If you think a warning or suspension is wrong, write to {support} within 14 days and tell us why. Where we can, someone who didn’t make the first decision will review it.</p>

      <h2>What we’re responsible for</h2>
      <p>We check riders’ documents before approving them, but we can’t promise how anyone will behave, or that a passenger or an item will arrive safely or on time. The app may sometimes be unavailable or contain mistakes. As far as the law allows, Komyuter isn’t liable for what customers and riders do, or for lost, damaged or late items. Nothing here takes away rights that Philippine law gives you, or our liability where the law doesn’t let us limit it.</p>

      <h2>Changes and law</h2>
      <p>If we change these terms, we’ll update this page and the date at the top. Philippine law applies.</p>
    </main>
  );
}
