/** The server no longer takes what this page sends, as the person signed out or was signed out. */
export class SignedOut extends Error {}

/** The server, or a proxy before it, doesn't take a part this large. */
export class PartTooLarge extends Error {}

/** What a page asks of the server. Every answer is JSON; anything else is a failure worth another try. */
export class Api {
  constructor({ formToken, ...paths }) {
    this.headers = { "X-Form-Token": formToken };
    this.paths = paths;
  }

  /** Which titles the dropped files are, by where each lay. */
  find(dropped) {
    return this.post(this.paths.findPath, dropped);
  }

  arrange(draft) {
    return this.post(this.paths.arrangePath, draft);
  }

  save(changes) {
    return this.post(this.paths.savePath, changes);
  }

  /** The picture at `address`, which the server gets, since browsers don't let a page read other sites. */
  async linkedPicture(address, signal) {
    return (await this.send(this.paths.linkedPicturePath, { address }, signal)).blob();
  }

  /** The titles of `type` that go with `words`, on the site that the server asks. */
  lookUp({ type, words }, signal) {
    return this.post(this.paths.lookUpPath, { type, words }, signal);
  }

  /** What isn't given of the titles in `keys` stays as it is; answers with those that `failed`. */
  changeSeveral(changes) {
    return this.post(this.paths.changeSeveralPath, changes);
  }

  deleteSeveral(deletion) {
    return this.post(this.paths.deleteSeveralPath, deletion);
  }

  /** The dialog that says what goes with the titles in `keys`, as HTML. */
  async askToDeleteSeveral(keys) {
    return (await this.send(this.paths.askToDeleteSeveralPath, { keys })).text();
  }

  /** What the title the site calls `id` is about; undefined where it doesn't say. */
  async describe(type, id, signal) {
    return (await this.post(this.paths.lookUpDescriptionPath, { type, id }, signal)).description;
  }

  /** Prepares a zip of the files at `paths` of the title in `key`, or of all it has, but for those `without`. */
  zip(key, { paths, without }) {
    return this.post(`${this.paths.titlesPath}/${key}/zip`, { paths, without });
  }

  /**
   * Where the browser gets the file at `path` of the title in `key` from. It is asked for here first: a browser that is
   * signed out would save the page to sign in on as the file.
   */
  async fileAddress(key, path) {
    const address = `${this.paths.titlesPath}/${key}/file?${new URLSearchParams({ path })}`;
    const asking = new AbortController();
    await this.read(address, asking.signal);
    asking.abort();
    return address;
  }

  /** What the account's titles say already, by field. */
  usedDetails() {
    return this.get(this.paths.usedDetailsPath);
  }

  async get(path) {
    return (await this.read(path)).json();
  }

  async read(path, signal) {
    const response = await fetch(path, { signal });
    // Someone signed out is led to the page to sign in on
    if (response.redirected) throw new SignedOut();
    this.check(response.status);
    return response;
  }

  async post(path, body, signal) {
    return (await this.send(path, body, signal)).json();
  }

  async send(path, body, signal) {
    const response = await fetch(path, {
      method: "POST",
      headers: { ...this.headers, "Content-Type": "application/json" },
      body: JSON.stringify(body),
      signal,
    });
    this.check(response.status);
    return response;
  }

  /**
   * Sends a part of the upload `id`, which starts at `offset` of its `size` bytes. A picture folder's go with those of
   * the saved chapter `addedTo`, where it has one. `onProgress` hears how much of the part has gone; only the older
   * request object says that.
   */
  uploadPart({ id, offset, size, isPictureFolder, addedTo, part, signal, onProgress }) {
    const query = new URLSearchParams({ offset, size, ...(isPictureFolder && { folder: true }), ...(addedTo && { addedTo }) });
    return new Promise((resolve, reject) => {
      const request = new XMLHttpRequest();
      request.open("PUT", `${this.paths.uploadsPath}/${id}?${query}`);
      request.setRequestHeader("Content-Type", "application/octet-stream");
      for (const [name, value] of Object.entries(this.headers)) request.setRequestHeader(name, value);
      request.upload.addEventListener("progress", (event) => onProgress(event.loaded));
      request.addEventListener("load", () => {
        try {
          this.check(request.status);
          resolve(JSON.parse(request.responseText));
        } catch (error) {
          reject(error);
        }
      });
      request.addEventListener("error", () => reject(new Error("Not reached")));
      request.addEventListener("abort", () => reject(signal.reason));
      signal.addEventListener("abort", () => request.abort(), { once: true });
      request.send(part);
    });
  }

  check(status) {
    if (status === 403) throw new SignedOut();
    if (status === 413) throw new PartTooLarge();
    if (status !== 200) throw new Error(`The server answered ${status}`);
  }
}
