import type { BalanceRefillMode, RefillIntervalUnit } from 'pico-data-provider';

export interface BalanceUpdateFields {
  user?: string;
  tokenCredits?: number;
  autoRefillEnabled?: boolean;
  refillIntervalValue?: number;
  refillIntervalUnit?: RefillIntervalUnit;
  refillAmount?: number;
  refillMode?: BalanceRefillMode;
  refillAnchor?: string | null;
  lastRefill?: Date;
  /** Written only together with `tokenCredits`: the credits that grant starts the period with */
  allotment?: number;
  allottedAt?: Date;
}
