import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import App from "./App.jsx";
import DeleteAccount from "./DeleteAccount.jsx";
import Privacy from "./Privacy.jsx";
import "./styles.css";

// The site's other pages; nginx answers every unknown path with index.html.
const pages = { "/delete-account": DeleteAccount, "/privacy": Privacy };
const Page = pages[window.location.pathname.replace(/\/+$/, "")] ?? App;

createRoot(document.getElementById("root")).render(
  <StrictMode>
    <Page />
  </StrictMode>,
);
