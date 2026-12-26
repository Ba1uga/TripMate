<template>
<svg class="scene" viewBox="0 0 700 650" role="img" aria-label="四位朋友围在桌边一起看路线地图">
    <defs><filter id="soft"><feDropShadow dx="0" dy="5" stdDeviation="5" flood-color="#52665c" flood-opacity=".12"/></filter></defs>
    <!-- floating travel tokens -->
    <g stroke="var(--line)" stroke-width="5" stroke-linejoin="round" filter="url(#soft)">
      <g transform="translate(115 58) rotate(-12)"><rect width="84" height="74" rx="20" fill="#fff"/><path d="M22 46h40l-5 15H27Z" fill="#d9b38b"/><path d="M28 42c0-9 8-14 14-9 4-10 19-8 20 1 10 1 11 14 3 18H31c-5-2-6-6-3-10Z" fill="#f2c36d"/><path d="M39 50v9m12-9v9"/></g>
      <g transform="translate(300 36) rotate(6)"><rect width="78" height="76" rx="20" fill="#fff"/><path d="M19 25h40v31H19z" fill="#f39aa9"/><path d="M19 32h40M29 26v28m20-28v28"/><path d="M23 20h32"/></g>
      <g transform="translate(495 78) rotate(10)"><rect width="84" height="74" rx="20" fill="#fff"/><path d="M19 23h46v35H19z" fill="#d6d1ee"/><path d="m30 23 5 9 8-9 5 9 8-9" fill="none"/><path d="M28 46h28"/></g>
      <g transform="translate(555 192) rotate(14)"><rect width="76" height="68" rx="20" fill="#fff"/><path d="m20 29 29-9 8 12-6 7-4 15-10-8-13 3z" fill="#9288ce"/><circle cx="34" cy="34" r="2" fill="#222"/><circle cx="48" cy="30" r="2" fill="#222"/></g>
    </g>
    <!-- route map backdrop -->
    <path d="M89 477c39-72 92-57 130-116 42-67 102-60 145-22 40 36 71 26 104-20 28-39 76-39 117-11" fill="none" stroke="#e5bc62" stroke-width="8" stroke-linecap="round" stroke-dasharray="2 0"/>
    <g fill="#fff" stroke="#e5bc62" stroke-width="6"><circle cx="91" cy="475" r="13"/><circle cx="220" cy="361" r="12"/><circle cx="364" cy="339" r="12"/><circle cx="468" cy="319" r="12"/><circle cx="583" cy="308" r="13"/></g>
    <!-- table -->
    <path d="M36 524 Q340 485 667 524v91H36Z" fill="#f0c997" stroke="var(--line)" stroke-width="6" stroke-linejoin="round"/>
    <!-- friend left, cap -->
    <g stroke="var(--line)" stroke-width="6" stroke-linejoin="round" stroke-linecap="round">
      <path d="M30 441c4-68 36-107 92-107 49 0 82 34 87 97l-8 100H38Z" fill="#9c91db"/>
      <path d="M44 358c16-47 87-58 123-18l-12 21c-24-10-56-5-81 15l-30 2Z" fill="#7f78bf"/><path d="M39 367c-27 4-41 20-40 43 28-2 49-10 67-25" fill="#7f78bf"/>
      <ellipse cx="104" cy="415" rx="48" ry="55" fill="#f3b2a6"/><path d="M73 414h3m48 0h3" stroke-width="8"/><path d="M93 435q12 10 24 0" fill="none" stroke-width="4"/>
      <path d="M42 477q52-38 105 0l32 104H32Z" fill="#a69de3"/><path d="M74 480v33m40-33v33" fill="none" stroke-width="4"/>
    </g>
    <!-- friend standing center -->
    <g stroke="var(--line)" stroke-width="6" stroke-linejoin="round" stroke-linecap="round">
      <path d="M205 367c-3-80 31-125 89-127 58-3 93 42 89 123l-16 69H220Z" fill="#fff1da"/>
      <path d="M223 278q20-57 75-54 51 4 72 48l-13 26q-40-19-78-8-31 8-49 24Z" fill="#493234"/>
      <ellipse cx="294" cy="326" rx="51" ry="57" fill="#f5b5aa"/><path d="M274 326h2m39 0h2" stroke-width="8"/><path d="M286 346q10 12 21 0" fill="none" stroke-width="5"/>
      <path d="M212 388q72-38 148 0l15 88H203Z" fill="#fff0d8"/>
      <path d="M350 390q26-20 34-58m-1-20q8-25 18-12l8 28q7-25 17-17l-3 36q-7 28-33 45" fill="#f5b5aa"/>
    </g>
    <!-- friend right -->
    <g stroke="var(--line)" stroke-width="6" stroke-linejoin="round" stroke-linecap="round">
      <path d="M445 427c1-76 35-117 92-114 58 3 87 44 84 112l30 140H431Z" fill="#b8d4bd"/>
      <path d="M464 348q12-54 69-54 48 2 69 46l-26 16q-35-26-82 3l-19 8Z" fill="#aba0e4"/>
      <ellipse cx="528" cy="385" rx="50" ry="54" fill="#f4b1a7"/><path d="M508 385h2m39 0h2" stroke-width="8"/><path d="M516 405q13 10 24-1" fill="none" stroke-width="5"/>
      <path d="M444 446q83-35 143 10l25 105H433Z" fill="#b8d4bd"/>
      <path d="M461 470q-29-20-43-41m-14-20q-15-18-21-6l9 25q-24-16-28-4l22 29q17 17 39 16" fill="#f4b1a7"/>
    </g>
    <!-- seated friend foreground -->
    <g stroke="var(--line)" stroke-width="6" stroke-linejoin="round" stroke-linecap="round">
      <path d="M208 494q-2-78 59-105 60-19 103 22 28 27 21 93l-16 60H204Z" fill="#f3a4b1"/>
      <path d="M226 430q10-67 72-69 49 1 71 49l-19 29q-18-21-42-20-35 2-58 37l-28 28Z" fill="#51373a"/>
      <ellipse cx="293" cy="451" rx="47" ry="52" fill="#f6b5aa"/><path d="M274 450h2m38 0h2" stroke-width="8"/><path d="M282 468q12 12 25 0" fill="none" stroke-width="5"/>
      <path d="M217 504q70-33 128 0l21 83H211Z" fill="#efa1b1"/><path d="M240 506q-22-26-10-34t27 19m80-4q16-24 23-11t-12 34" fill="#f6b5aa"/>
    </g>
    <!-- laptop + map -->
    <g stroke="var(--line)" stroke-width="6" stroke-linejoin="round"><path d="M188 506h236l25 116H166Z" fill="#d9e3e1"/><path d="M199 515h214l16 90H184Z" fill="#eef4f1"/><path d="M166 622h287l-18 15H181Z" fill="#c0cfca"/><path d="M227 559c21-26 42 15 62-6s34-5 49 4 37-20 54-10" fill="none" stroke="#e1b95d" stroke-width="5"/><circle cx="228" cy="559" r="5" fill="#278d69"/><circle cx="288" cy="553" r="5" fill="#278d69"/><circle cx="338" cy="557" r="5" fill="#278d69"/><circle cx="391" cy="547" r="5" fill="#278d69"/></g>
    <!-- travel cup -->
    <g stroke="var(--line)" stroke-width="5" stroke-linejoin="round"><path d="M65 532h68l-8 75H75Z" fill="#fff4df"/><path d="M62 530h75v15H62z" fill="#fff"/><path d="M98 526v-28" stroke-width="7"/><path d="M84 565h31m-29 14h27" stroke="#bc8e70"/></g>
    <!-- small cat observer -->
    <g stroke="var(--line)" stroke-width="5" stroke-linejoin="round"><path d="M455 610q2-52 40-62l-2-28 27 16q16-5 29 1l25-18 1 34q20 15 19 57Z" fill="#fff9eb"/><path d="M493 585h2m42 0h2" stroke-width="7"/><path d="M515 596l5 4 5-4m-5 4v6m-20-1q-15 0-20-6m54 6q15 0 20-6" fill="none" stroke-width="3"/></g>
  </svg>
</template>
