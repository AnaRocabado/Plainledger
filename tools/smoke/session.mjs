// A browser-like session for smoke tests: Node's fetch keeps no cookies, so this keeps the jar and
// sends the raw XSRF-TOKEN cookie back in the X-XSRF-TOKEN header on state-changing requests,
// as the web app does (spec 002, ADR-0007).

const SAFE_METHODS = new Set(["GET", "HEAD", "OPTIONS"]);

export class Session {
  #baseUrl;
  #cookies = new Map();

  constructor(baseUrl) {
    this.#baseUrl = baseUrl;
  }

  cookie(name) {
    return this.#cookies.get(name);
  }

  async request(method, path, body) {
    const headers = { Accept: "application/json" };
    if (!SAFE_METHODS.has(method)) {
      if (!this.#cookies.has("XSRF-TOKEN")) await this.request("GET", "/api/auth/csrf");
      headers["X-XSRF-TOKEN"] = this.#cookies.get("XSRF-TOKEN");
    }
    if (body !== undefined) headers["Content-Type"] = "application/json";
    if (this.#cookies.size > 0) {
      headers.Cookie = [...this.#cookies].map(([name, value]) => `${name}=${value}`).join("; ");
    }
    const response = await fetch(new URL(path, this.#baseUrl), {
      method,
      headers,
      body: body === undefined ? undefined : JSON.stringify(body),
      redirect: "manual",
    });
    for (const setCookie of response.headers.getSetCookie()) {
      const [pair, ...attributes] = setCookie.split(";");
      const separator = pair.indexOf("=");
      const name = pair.slice(0, separator).trim();
      const value = pair.slice(separator + 1).trim();
      const expired = value === "" || attributes.some((attribute) => /^\s*max-age=0\s*$/i.test(attribute));
      if (expired) this.#cookies.delete(name);
      else this.#cookies.set(name, value);
    }
    return { response, body: await response.text() };
  }

  /** Registers the account, or logs in if it already exists: smoke tests can run again and again. */
  async signIn(email, password) {
    let result = await this.request("POST", "/api/auth/register", { email, password });
    if (result.response.status === 409) {
      result = await this.request("POST", "/api/auth/login", { email, password });
    }
    if (![200, 201].includes(result.response.status)) {
      throw new Error(`Could not sign in: ${result.response.status} ${result.body}`);
    }
    return result;
  }
}
