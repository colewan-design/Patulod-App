import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import App from "./App.jsx";
import DeleteAccount from "./DeleteAccount.jsx";
import Download from "./Download.jsx";
import Privacy from "./Privacy.jsx";
import Terms from "./Terms.jsx";
import "./styles.css";

// The site's other pages; nginx answers every unknown path with index.html.
const pages = { "/delete-account": DeleteAccount, "/download": Download, "/privacy": Privacy, "/terms": Terms };
const Page = pages[window.location.pathname.replace(/\/+$/, "")] ?? App;

createRoot(document.getElementById("root")).render(
  <StrictMode>
    <Page />
  </StrictMode>,
);
