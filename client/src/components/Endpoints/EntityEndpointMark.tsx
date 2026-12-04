import { Sparkles } from '@pico/client';
import { EModelEndpoint } from 'pico-data-provider';

export function isEntityEndpoint(endpoint?: string | null): boolean {
  return (
    endpoint === EModelEndpoint.agents ||
    endpoint === EModelEndpoint.assistants ||
    endpoint === EModelEndpoint.azureAssistants
  );
}

export function EntityEndpointMark({
  endpoint,
  className = 'icon-md shrink-0',
}: {
  endpoint?: string | null;
  className?: string;
}) {
  if (endpoint === EModelEndpoint.agents) {
    return (
      <img
        src="assets/pico-orb.png"
        alt=""
        aria-hidden="true"
        className={`${className} rounded-full object-cover`}
      />
    );
  }

  if (endpoint === EModelEndpoint.assistants || endpoint === EModelEndpoint.azureAssistants) {
    return <Sparkles className={className} aria-hidden="true" />;
  }

  return null;
}
