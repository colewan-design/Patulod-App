/** Calls the Komyuter API; a failure throws an Error whose message can be shown. */
export async function api(path, { token, ...options } = {}) {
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

export const post = (path, data) => api(path, { method: "POST", body: JSON.stringify(data) });
