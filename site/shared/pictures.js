// The addresses of the pictures a script shows. The page lists them (`#pictures`), where build.py gives them their hashed
// names and check.py weighs them: no script writes a path.

const page = typeof document === "undefined" ? null : document;
const listed = new Map(
  [...(page?.querySelectorAll("#pictures [data-picture]") ?? [])].map((el) => [el.dataset.picture, new URL(el.dataset.src ?? el.dataset.srcLater, page.baseURI).href]),
);

/** The address of a picture by its name in the list, "card/lunaplays" or "emote/Blaze". */
export const picture = (name) => listed.get(name) ?? "";
