/* What every route shares: errors that a person may read, JSON in and out. */
export class Failure extends Error {
  /* `code` is for the apps, `message` for the person, `more` goes along in the answer. */
  constructor(status, code, message, more = {}) { super(message); this.status = status; this.code = code; this.more = more; }
}
export const json = (status, body) => new Response(JSON.stringify(body ?? {}), { status, headers: { "content-type": "application/json" } });
export async function readJson(request, maximum = 16 * 1024) {
  const large = () => new Failure(413, "large", "That is too much at once.");
  if (Number(request.headers.get("content-length") || 0) > maximum) throw large();
  const parts = []; let size = 0;
  if (request.body) for await (const part of request.body) { size += part.length; if (size > maximum) throw large(); parts.push(part); }
  const bytes = new Uint8Array(size); let at = 0;
  for (const part of parts) { bytes.set(part, at); at += part.length; }
  try { const value = JSON.parse(new TextDecoder().decode(bytes) || "{}"); if (value && typeof value === "object" && !Array.isArray(value)) return value; } catch {}
  throw new Failure(400, "body", "The request could not be read.");
}
