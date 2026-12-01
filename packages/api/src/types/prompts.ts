import type { IPromptGroup as IPromptGroup } from '@pico/data-schemas';

export interface PromptGroupsListResponse<T = IPromptGroup> {
  promptGroups: T[];
  pageNumber: string;
  pageSize: string;
  pages: string;
  has_more: boolean;
  after: string | null;
}
