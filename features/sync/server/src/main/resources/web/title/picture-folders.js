// A comic's chapter can be a folder of pictures. It is one file of the title then, whose `pictures` are sent together,
// as devices send theirs.

/** `files` by path, with those in one of `folders` as the folder they are in. */
export function mergePictureFolders(files, folders) {
  if (folders.size === 0) return files;
  const merged = new Map();
  for (const file of files.values()) {
    const folder = folderHolding(file.path, folders);
    if (!folder || !file.source) {
      merged.set(file.path, file);
      continue;
    }
    const name = file.path.slice(folder.length + 1);
    // Katari shows no pictures from folders inside a chapter's
    if (!name.includes("/")) merged.set(folder, withPicture(merged.get(folder), folder, { name, file: file.source }));
  }
  return merged;
}

/** `files` by path, with the pictures of folders that aren't saved yet as files of their own. */
export function splitPictureFolders(files) {
  const split = new Map();
  for (const file of files.values()) {
    if (!file.pictures) {
      split.set(file.path, file);
      continue;
    }
    file.upload?.cancel();
    for (const picture of file.pictures) {
      const path = `${file.path}/${picture.name}`;
      split.set(path, {
        path,
        isPictureFolder: false,
        size: picture.file.size,
        modifiedAt: picture.file.lastModified,
        isNew: true,
        source: picture.file,
        sent: 0,
      });
    }
  }
  return split;
}

function withPicture(folder, path, picture) {
  // What was sent of it already is without this picture
  folder?.upload?.cancel();
  const pictures = [...(folder?.pictures ?? []).filter((other) => other.name !== picture.name), picture];
  return {
    path,
    isPictureFolder: true,
    size: pictures.reduce((size, { file }) => size + file.size, 0),
    modifiedAt: Math.max(...pictures.map(({ file }) => file.lastModified)),
    isNew: true,
    pictures,
    // The saved chapter the pictures are added to, by its content
    addedTo: folder?.pictures ? folder.addedTo : folder?.sha256,
    sent: 0,
  };
}

function folderHolding(path, folders) {
  for (let folder = path; folder; folder = folder.slice(0, Math.max(folder.lastIndexOf("/"), 0))) {
    if (folders.has(folder)) return folder;
  }
  return undefined;
}

/** What is sent of a folder of `pictures`: the length of their list, the list, and the pictures one after the other. */
export function packPictures(pictures) {
  const list = new TextEncoder().encode(JSON.stringify(pictures.map(({ name, file }) => ({ name, size: file.size }))));
  const length = new DataView(new ArrayBuffer(4));
  length.setUint32(0, list.length);
  return new Blob([length.buffer, list, ...pictures.map(({ file }) => file)]);
}
