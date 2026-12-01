import type { ComposerHost } from '@pico/chat/react';
import { useShortcutAriaKey, useShortcutDisplay } from '~/hooks/useKeyboardShortcuts';
import useComposerBindings from '~/hooks/Input/useComposerBindings';
import CommandList from '~/components/Chat/Input/CommandList';

/** The app's capabilities for the composer controls in `@pico/chat`. */
export const appComposerHost: ComposerHost = {
  useComposerBindings,
  useShortcutDisplay,
  useShortcutAriaKey,
  renderCommandList: (props) => <CommandList {...props} />,
};

export { ComposerHostProvider, useComposerHost } from '@pico/chat/react';
