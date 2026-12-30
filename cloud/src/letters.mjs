/* The emails, all in one place: short, and with the code where a notification shows it. */
const code = (digits) => `${digits.slice(0, 3)} ${digits.slice(3)}`;
const html = (paragraphs, digits) => `<!doctype html><html><body style="margin:0;padding:40px 24px;background:#ffffff;color:#121212;font:16px/1.5 -apple-system,'Segoe UI',Roboto,sans-serif"><div style="max-width:440px;margin:auto"><div style="font-weight:800;font-size:22px;color:#FF0059">QBo</div>${digits ? `<p style="font-size:44px;font-weight:700;letter-spacing:4px;margin:28px 0 20px">${code(digits)}</p>` : ""}${paragraphs.map((line) => `<p style="margin:16px 0">${line.replace(/&/g, "&amp;").replace(/</g, "&lt;")}</p>`).join("")}</div></body></html>`;
const letter = (to, subject, paragraphs, digits) => ({ to, subject, text: [...(digits ? [code(digits)] : []), ...paragraphs].join("\n\n"), html: html(paragraphs, digits) });
const LIFE = "It works for ten minutes.";

export const signIn = (to, digits) => letter(to, `${code(digits)} is your QBo code`, [`Type it in QBo to sign in. ${LIFE}`, "If you did not ask for it, ignore this email: nobody gets in without the code."], digits);
export const newAddress = (to, digits) => letter(to, `${code(digits)} confirms your new address`, [`Type it in QBo to use this address from now on. ${LIFE}`, "If you did not ask for this, ignore this email."], digits);
export const addressChanged = (to, next) => letter(to, "Your QBo address changed", [`Your account now uses ${next}.`, "If this was not you, reply to this email."]);
export const deletion = (to, digits) => letter(to, `${code(digits)} deletes your QBo account`, [`Type it in QBo to delete your account, the solves and the recordings stored with it. ${LIFE}`, "What is on your own devices stays there.", "If you did not ask for this, do not share the code, and sign out the devices you do not recognise."], digits);
export const deleted = (to) => letter(to, "Your QBo account is gone", ["Your account and everything stored with it were deleted. What is on your own devices is still there."]);
