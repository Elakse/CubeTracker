/* What each plan allows. Solves are for everyone; recordings, which cost real storage, are for subscribers. */
const GB = 2 ** 30;
export const PLANS = {
  free: { videoBytes: 0 },
  plus: { videoBytes: 50 * GB },
};
/* One recording. Cloudflare refuses request bodies over 100 MB before they reach us. */
export const MAX_VIDEO_BYTES = 95 * 2 ** 20;
/* After a subscription ends, recordings can still be downloaded for this long. */
export const GRACE = 60 * 86400e3;
export const planOf = (account, now) => (account.plan !== "free" && account.plan in PLANS && account.plan_until > now ? account.plan : "free");
