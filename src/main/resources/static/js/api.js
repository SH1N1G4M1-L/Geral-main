// Pequeno helper para chamadas fetch usadas pelas páginas
async function fetchJson(url, options = {}) {
  const res = await fetch(url, options);
  if (!res.ok) {
    const text = await res.text();
    let msg = `Erro ${res.status} ${res.statusText}`;
    try { msg = JSON.parse(text).message || text; } catch (e) { /* não JSON */ }
    throw new Error(msg);
  }
  // Se não houver conteúdo, retornar null
  if (res.status === 204 || res.headers.get('content-length') === '0') return null;
  return res.json();
}
window.api = { fetchJson };