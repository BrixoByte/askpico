import { useTurns } from '@pico/chat/react';
import type { ChatTurnsParams } from '@pico/chat/react';
import useTurnServices from './services';

export {
  getRegenerateTargetResponseMessage,
  getRegenerateSubmissionMessages,
  getPreliminaryRegenerateResponseMessageId,
} from '@pico/chat';

/** The package's `useTurns` over the app's services: what `useChatHelpers` runs for a pane. */
export default function useChatFunctions({
  index = 0,
  ...params
}: Omit<ChatTurnsParams, 'index'> & { index?: number }) {
  const turnsParams = { index, ...params };
  return useTurns(turnsParams, useTurnServices(turnsParams));
}
