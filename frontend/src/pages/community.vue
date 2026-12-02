<!--
SPDX-FileCopyrightText: NOI Techpark <digital@noi.bz.it>

SPDX-License-Identifier: AGPL-3.0-or-later
-->

<template>
  <div class="bg-light pb-5">
    <div class="container p-4 font-larger">
      <h1>Community</h1>
      <p>
        All companies, institutions and experts that are cooperating in this
        project.
      </p>
      <h2 id="partners">Partners</h2>
      <p>
        Partners worked together to establish the Open Data Hub Web Component
        Store.
      </p>
      <div class="logo_container">
        <a class="img_container" href="https://noi.bz.it">
          <img src="/NOI-logo.png" height="100" />
        </a>
        <a class="img_container" href="https://konverto.eu">
          <img src="/KONVERTO_Logo.png" width="350" />
        </a>
        <a class="img_container" href="https://idm-suedtirol.com">
          <img src="/IDM-logo.png" height="100" />
        </a>
      </div>
      <h2 id="publishers">Publishers</h2>
      <p>
        Publishers have developed Web Components, that are published on the
        Store.
      </p>
      See Author tags inside
      <router-link class="text-secondary" to="/">Dashboard</router-link>.
      <h2 id="contributors">Contributors</h2>
      <p>
        Contributors have developed parts of the Open Data Hub Web Component
        Store itself.
      </p>
      See
      <a
        class="text-secondary"
        href="https://github.com/noi-techpark/odh-web-components-store/graphs/contributors"
        >Contributors on GitHub</a
      >
      for further details.
    </div>
  </div>
</template>
