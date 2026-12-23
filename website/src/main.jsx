import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import App from "./App.jsx";
import DeleteAccount from "./DeleteAccount.jsx";
import "./styles.css";

// The site has one other page; nginx answers every unknown path with index.html.
const isDeleteAccount = window.location.pathname.replace(/\/+$/, "") === "/delete-account";

createRoot(document.getElementById("root")).render(
  <StrictMode>
    {isDeleteAccount ? <DeleteAccount /> : <App />}
  </StrictMode>,
);
