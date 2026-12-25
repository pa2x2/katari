export interface GuideTopic {
  id: string;
  title: string;
}

export interface GuideSection extends GuideTopic {
  /** The subheadings inside the section, listed under it while it is being read. */
  topics?: GuideTopic[];
}
