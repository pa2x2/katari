// All pages of the local source. The server writes each of them (LocalSourceView.kt), and this shows one in place of
// another, so that what the person added or changed goes on being sent and saved meanwhile: each title in the works is a
// TitleWork, which knows no page.
import { openAdding } from "../adding/main.js";
import { openTitle } from "../editor/main.js";
import { openImport } from "../importing/main.js";
import { UploadLine } from "../title/uploads.js";
import { openTitles } from "../titles/main.js";
import { Api } from "./api.js";
import { Notices } from "./notices.js";
import { Pages, pageData } from "./pages.js";
import { SendingPanel } from "./sending-panel.js";
import { Works } from "./works.js";

const data = pageData("local-source-data");
const api = new Api(data);
const notices = new Notices();
const works = new Works();
const pages = new Pages({
  listPath: data.listPath,
  views: { titles: openTitles, add: openAdding, title: openTitle, import: openImport },
  context: { data, api, works, notices, line: new UploadLine(data.partBytes) },
});
new SendingPanel({ works, notices });
works.addEventListener("saved", ({ work, what, undo }) => {
  notices.tell(what, { about: work.title.key, action: undo && "Undo", onAction: undo });
});
works.addEventListener("added", () => pages.refresh());
window.addEventListener("beforeunload", (event) => {
  if (works.isUnfinished || pages.view.isUnfinished) event.preventDefault();
});
pages.start();
