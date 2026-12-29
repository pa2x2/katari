import type { APIContext } from "astro";
import { type ReadmeTheme, readmeThemes, renderReadmePanels } from "../social/readme-panels.ts";

export function getStaticPaths() {
  return readmeThemes.map((theme) => ({ params: { theme }, props: { theme } }));
}

export async function GET({ props }: APIContext<{ theme: ReadmeTheme }>): Promise<Response> {
  return new Response(await renderReadmePanels(props.theme), { headers: { "content-type": "image/png" } });
}
