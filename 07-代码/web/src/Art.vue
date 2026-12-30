<script setup lang="ts">
defineProps<{sku:string}>()
</script>
<template>
 <svg class="art" viewBox="0 0 48 48" aria-hidden="true">
 <g v-if="sku==='JMU-001'">
  <rect width="48" height="48" rx="10" fill="#e6f2ff"/><ellipse cx="24" cy="38" rx="17" ry="3" fill="#9acaf0"/>
  <path fill="#eb8c62" stroke="white" stroke-width="2" d="M8 36V19l9-6 7-6 7 6 9 6v17H29v-9a5 5 0 0 0-10 0v9Z"/>
  <path d="M6 18q10 0 18 -10q7 10 18 10l-4 3H10" fill="#b94032"/><path stroke="#fff0c8" stroke-width="3" d="M13 24v12m22 0V24M16 18h16"/>
 </g>
 <g v-else-if="sku==='JMU-002'">
  <rect width="48" height="48" rx="10" fill="#fff1db"/><g transform="rotate(21 24 24)"><circle cx="18" cy="13" r="8" stroke="#768292" stroke-width="2" fill="none"/><path d="M18 15v9" stroke="#505f77" stroke-width="3"/>
  <path d="M13 38V26l6-7 6 6 7-4 6 6v11Z" stroke="#fff" stroke-width="2" fill="#d46843"/>
  <path d="M16 29h18m-18 5h18" stroke="#385c7d" stroke-width="3" stroke-dasharray="3 2"/></g>
 </g>
 <g v-else-if="sku==='JMU-003'">
  <rect width="48" height="48" rx="10" fill="#fbe9e9"/><g transform="rotate(-12 24 24)"><rect x="6" y="12" width="36" height="25" fill="#f5ad96" rx="2"/><rect x="6" y="10" width="36" height="25" fill="#fffefa" rx="2"/>
  <path d="M9 28v-8l11 -6 8 6v8" fill="#d86c46"/><path d="M11 26h15" stroke="#ffddaa" stroke-width="6" stroke-dasharray="2 2"/><path d="M31 15h8v6h-8" fill="#9abcd7"/><path stroke="#afac98" d="M30 26h9m-9 3h8"/></g>
 </g>
 <g v-else-if="sku==='LUN-001'">
  <rect width="48" height="48" rx="10" fill="#ecebff"/><circle cx="24" cy="24" r="16" fill="#365195" stroke="#e4af54" stroke-width="2"/>
  <path d="M25 13a11 11 0 1 0 9 16Q18 30 25 13M31 14l1 4 4 1-4 1-1 4-1-4-4-1 4-1Z" fill="#ffe79b"/>
 </g>
 <g v-else-if="sku==='JMU-004'">
  <rect width="48" height="48" rx="10" fill="#e1f5ef"/><path d="M17 22q0-26 14 0" fill="none" stroke="#b78e57" stroke-width="3"/>
  <path d="M11 17h26l-2 23H13" fill="#f9dcaa" stroke="#d1aa70"/><path d="M15 31q6 9 18-3q-7 4-18 0" fill="#287890"/>
 </g>
 <g v-else>
  <rect width="48" height="48" rx="10" fill="#ffefe2"/><g transform="rotate(9 24 24)"><path fill="#ff945b" stroke="white" stroke-width="2" d="M11 7h26v34H11z"/>
  <circle cx="26" cy="21" r="7" fill="#ffda85"/><path d="M12 27l24 -6v19H12" fill="#377ec0"/><path d="M12 31l24 4v5H12" fill="#22486d"/></g>
 </g>
 </svg>
</template>
