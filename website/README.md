# Website

The Wrock Client landing page, live at **https://wrock-client.pages.dev** (Cloudflare Pages).
Every Download button links to this GitHub repository.

```
website/
  src/                 the site: edit these
    index.html         the whole page (HTML, CSS and JS in one file)
    img/*.jpg          in-game screenshots (1280x720 JPEG, quality ~82)
    _headers           caching and security headers for Cloudflare Pages
  build_worker.py      bundles src/ into dist/_worker.js (see "Deploying" below)
  dist/                build output, not committed
```

## Editing

Open `src/index.html` in a browser to preview; no build step is needed. A few things to know:

- **Colors** are the client's own theme (`Theme.java`): accent `#8b5cf6`, second accent `#22d3ee`,
  panels `#141218` / `#1e1b26`. They're CSS variables at the top of the `<style>` block.
- **Screenshots** in the gallery are listed in the `shots` array in the script at the bottom;
  the module list is the `mods` array. Keep them in sync with the mod when it changes.
- **Motion** respects the visitor's "reduce motion" setting. Keep that when adding animation.
- **New screenshots**: save them as 1280x720 JPEG around quality 82 (the existing ones are
  60-200 KB each) so the page stays fast.

## Deploying

**Automatic:** every push to `main` that changes `website/` runs
`.github/workflows/deploy-website.yml`, which checks the site and publishes `website/src`.
It needs two repository secrets (Settings → Secrets and variables → Actions):

| Secret | Value |
|---|---|
| `CLOUDFLARE_API_TOKEN` | A Cloudflare API token with **Account → Cloudflare Pages → Edit** |
| `CLOUDFLARE_ACCOUNT_ID` | Your Cloudflare account ID (dashboard sidebar, or **Workers & Pages → Overview**) |

**By hand:**

```
npx wrangler pages deploy website/src --project-name wrock-client --branch main
```

**Fallback, single script:** if Cloudflare's asset upload fails in your environment (it
authenticates uploads with a short-lived key, which some network proxies overwrite), build a
self-contained `_worker.js` and deploy that instead. It serves exactly the same files:

```
python3 website/build_worker.py --check
curl -X POST "https://api.cloudflare.com/client/v4/accounts/$CLOUDFLARE_ACCOUNT_ID/pages/projects/wrock-client/deployments" \
  -H "Authorization: Bearer $CLOUDFLARE_API_TOKEN" \
  -F 'manifest={}' -F 'branch=main' \
  -F '_worker.js=@website/dist/_worker.js;filename=_worker.js;type=application/javascript+module'
```
