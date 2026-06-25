export interface Replier {
    (p0: string): number;
}
export interface ISnowflake {
    id: number;
}
export interface IMentionable extends ISnowflake {
}
export interface Guild extends ISnowflake {
    memberCount: number;
    name: string;
    iconUrl: string;
    getRoles(): Role[];
}
export interface Role extends IMentionable, ISnowflake, IPermissionHolder {
    guild: Guild;
    /**
     * The primary colour of this role.
     */
    color: number;
    name: string;
}
export interface IPermissionHolder extends ISnowflake {
}
