/**
 * The account side of the showcase sources, for trying what a source behind a sign-in does: a sign-in page that sets a
 * session cookie, the signed-in user's follows, and the rules the extension reads to decide what needs the session
 * and which feeds it no longer offers. Both rule lists are empty unless serve.ts is told otherwise, so the screenshot
 * pipeline never meets a sign-in.
 */
import type { IncomingMessage, ServerResponse } from "node:http";

export interface AccountRules {
  /** Chapters, as `<work id>/<chapter number>`, that open only with a session. */
  membersOnly: string[];
  /** Feed ids the sources stop offering. */
  withdrawnFeeds: string[];
}

const SESSION_COOKIE = "showcase_session";

/** What the signed-in user follows, by work id; each source lists the ones it has. */
const FOLLOWS = ["pepper-carrot-en", "pepper-carrot-ja", "treasure-island", "moby-dick", "frankenstein", "caminandes"];

/** Answers [request] when it is for an account path, and returns whether it was. */
export function respondToAccount(
  pathname: string,
  request: IncomingMessage,
  response: ServerResponse,
  rules: AccountRules,
): boolean {
  switch (pathname) {
    case "/account/rules.json":
      json(response, 200, rules);
      return true;
    case "/account/session":
      response.writeHead(signedIn(request) ? 204 : 401).end();
      return true;
    case "/account/follows.json":
      if (signedIn(request)) json(response, 200, { works: FOLLOWS });
      else response.writeHead(401).end();
      return true;
    case "/account/sign-in":
      page(response, {}, "Sign in", `<p>Sign in to the showcase sources.</p><a href="/account/sign-in/done">Sign in</a>`);
      return true;
    case "/account/sign-in/done":
      page(
        response,
        { "Set-Cookie": `${SESSION_COOKIE}=1; Path=/; Max-Age=31536000` },
        "Signed in",
        "<p>You are signed in. Go back to Katari.</p>",
      );
      return true;
    case "/account/sign-out":
      page(response, { "Set-Cookie": `${SESSION_COOKIE}=; Path=/; Max-Age=0` }, "Signed out", "<p>Signed out.</p>");
      return true;
    default:
      return false;
  }
}

function signedIn(request: IncomingMessage): boolean {
  return (request.headers.cookie ?? "").split(";").some((cookie) => cookie.trim() === `${SESSION_COOKIE}=1`);
}

function json(response: ServerResponse, status: number, body: unknown): void {
  response.writeHead(status, { "Content-Type": "application/json; charset=utf-8" }).end(JSON.stringify(body));
}

function page(response: ServerResponse, headers: Record<string, string>, title: string, body: string): void {
  response
    .writeHead(200, { ...headers, "Content-Type": "text/html; charset=utf-8" })
    .end(
      `<!DOCTYPE html><html><head><meta name="viewport" content="width=device-width"><title>${title}</title></head>` +
        `<body style="font-family: sans-serif; font-size: 1.25rem; padding: 2rem">${body}</body></html>`,
    );
}
