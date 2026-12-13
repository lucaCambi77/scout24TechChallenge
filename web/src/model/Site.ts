export default interface Site {
    version?: string,
    title?: string,
    headingTags?: Record<string, number>,
    hasLoginForm?: boolean,
    internalLinks?: number,
    externalLinks?: number,
    hyperLinksMap?: Record<string, number>
}
