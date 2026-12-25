/* Pengganti kecil untuk core/log.js Yomitan; hanya `warn` yang dipakai language-transformer.js. */
export const log = {warn: (/** @type {unknown} */ e) => { console.warn(e); }};
