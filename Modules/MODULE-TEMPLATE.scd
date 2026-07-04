NameOfModule : MT_Module {

	var <synth, cb;

	// *initClass {
	// 	StartUp.defer {
	//
	// 	}
	// }

	init {
		arg inBus_, outBus_, target, parent_, action;

		this.connectWithParent(parent_);

		cb = Bus.control(target.server);

		// synth =

		// <gui-stuff>

		// </gui-stuff>

		// this.finishGUI;

		action.(this);
	}

	free {
		this.removeAssignmentsFromHIDManager;
		synth.set(\gate,0);
		cb.free;
		win.close;
	}

	run {
		arg bool;
		if(bool){ synth.run(true) };
		synth.set(\pauseGate,bool.asInteger);
	}
}