import SwiftUI

struct PhotosScreen: View {
    var body: some View {
        ScrollView {
            #if DEBUG
                SamplePhotos()
            #endif
        }
        .background(.surface)
        .navigationTitle(Text(.photos))
    }
}
