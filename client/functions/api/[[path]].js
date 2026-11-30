const DEFAULT_API_ORIGIN = 'https://askpico-newapi-production.up.railway.app';

export async function onRequest(context) {
  const { request, env } = context;
  const origin = env.API_ORIGIN || DEFAULT_API_ORIGIN;
  const incoming = new URL(request.url);
  const target = new URL(incoming.pathname + incoming.search, origin);
  return fetch(new Request(target, request));
}
