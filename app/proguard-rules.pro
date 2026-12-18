# R8 rules for Xtra TV's release build. The libraries ship their own (kotlinx.serialization, OkHttp, Media3, Hilt,
# Coil); a rule goes here only for a crash seen in the release build, with a line on why.

# Navigation finds a route's enum argument by its class name (Class.forName of the serial name, the source's name):
# renamed by R8, SearchGroup is not found and SearchAllRoute's destination fails when the graph is built at start.
-keepnames class io.github.andrianleah.xtratv.core.model.SearchGroup
