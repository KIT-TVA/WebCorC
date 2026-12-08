# WebCorC Wiki
Configure the wiki by editing `mkdocs.yml`. All wiki files are located in `docs`.

## Building
Install the dependencies once, then start a local preview from the root folder:
```sh
pip install -r requirements.txt
mkdocs serve
```

## Contributing
Direct pushes to the `wiki` branch are blocked. Create a branch from `wiki`, push your changes, and open a pull request into `wiki`.

## Deploying
Every push to the `wiki` branch, including a merged pull request, deploys the wiki automatically via the GitHub Action in `.github/workflows/deploy-wiki.yml`. The action fails, without deploying, if the build has warnings such as broken links. It can also be started manually from the *Actions* tab.

The page will be available at https://kit-tva.github.io/WebCorC/. The generated files are hosted in the `gh-pages` branch. Do not run `mkdocs gh-deploy` locally; let the action deploy.