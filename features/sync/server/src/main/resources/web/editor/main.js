// The page a title of the local source is added or edited on. The server writes everything that stays in place
// (TitleEditorPage.kt), and sorts the title's files as the apps would show them (TitleArranging.kt) each time they
// change. What the person sets is kept in one Title (title.js); each part of the page draws itself from it.
import { Api } from "../localsource/api.js";
import { byId } from "../localsource/dom.js";
import { LibraryChoice } from "../localsource/library.js";
import { Arranging } from "./arranging.js";
import { ChapterList } from "./chapter-list.js";
import { ChapterPanel } from "./chapter-panel.js";
import { showDetails } from "./details.js";
import { showFiles } from "./files-card.js";
import { showPictures } from "./pictures.js";
import { Saving } from "./saving.js";
import { Title } from "./title.js";
import { showUnplaced } from "./unplaced.js";
import { Uploads } from "./uploads.js";

const data = JSON.parse(document.getElementById("editor-data").textContent);
const api = new Api(data);
const title = new Title(data);
const uploads = new Uploads(title, api, data.partBytes);
const arranging = new Arranging(title, api, uploads);
const panel = new ChapterPanel(title);
const list = new ChapterList(title, panel);
const library = new LibraryChoice(data.profiles, {
  isNew: title.isNew,
  kind: () => title.type,
  onChange: () => {
    title.isChanged = true;
    title.redraw();
  },
});
const saving = new Saving({ title, api, uploads, arranging, panel, library, data });
uploads.addEventListener("progress", () => list.progressed());
const parts = [
  showFiles(title, uploads, arranging, saving),
  showPictures(title),
  showDetails(title, saving),
  () => library.draw(),
  () => list.draw(),
  () => panel.draw(),
  showUnplaced(title),
  () => saving.draw(),
];

const draw = () => parts.forEach((part) => part());
title.addEventListener("change", draw);
draw();
// Until here, what is typed would have been replaced by what the title has
byId("editor-columns").inert = false;
