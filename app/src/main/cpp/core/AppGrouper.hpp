#pragma once
#include <vector>
#include <string>
#include <map>
#include <algorithm>

namespace frais {
    struct AppData {
        int index;
        long usageTime;
        int primaryTagId;
    };

    struct GroupData {
        int tagId;
        std::vector<int> appIndices;
        long maxUsageTime = -1;
    };

    class AppGrouper {
    public:
        static std::vector<GroupData> groupAndSort(const std::vector<AppData>& apps);
    };
}
