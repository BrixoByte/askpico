import { memo } from 'react';
import { MessageFiles } from '@pico/chat/components';
import type { TMessage } from 'pico-data-provider';
import '~/Providers/MessagePartsHostContext';

const Files = ({ message }: { message?: TMessage }) => <MessageFiles files={message?.files} />;

export default memo(Files);
