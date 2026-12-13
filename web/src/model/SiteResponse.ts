import Site from "./Site";

export default interface SiteResponse {
    success: boolean,
    entity?: Site,
    errorMessage?: string[]
}
