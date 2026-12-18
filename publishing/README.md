# Publishing CompBuildConfig

The GitHub Packages workflow can be started manually from Actions on main. It runs tests and publishes both the plugin marker and implementation. Update the project version before publishing a new release. The workflow uses the repository token only during publication.

The optional publishAllPublicationsToCentralStagingRepository task writes an unsigned local Maven repository under build/central-staging. Provide centralRepoUrl (HTTPS Git repository without .git), centralLicense and centralLicenseUrl as Gradle properties. This task does not publish to Sonatype.
